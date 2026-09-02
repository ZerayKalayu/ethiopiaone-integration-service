-- V24: Workflow corrections — notes/comments thread + citizen resubmission support.
--
-- 1. Widen application_status and add INFORMATION_REQUESTED so an application can
--    be sent back to the citizen for correction.
-- 2. Add correction-tracking columns to citizen_applications.
-- 3. Create task_note (comment + correction request audit trail).

-- ── 1. Status widening + new value ──────────────────────────────────────────────
ALTER TABLE public.citizen_applications
    ALTER COLUMN application_status TYPE VARCHAR(32);

ALTER TABLE public.citizen_applications
    DROP CONSTRAINT IF EXISTS chk_application_status;

ALTER TABLE public.citizen_applications
    ADD CONSTRAINT chk_application_status
        CHECK (application_status IN (
            'DRAFT', 'SUBMITTED', 'RECEIVED', 'UNDER_REVIEW',
            'APPROVED', 'REJECTED', 'COMPLETED', 'CANCELLED',
            'INFORMATION_REQUESTED'
        ));

-- ── 2. Correction-tracking columns ──────────────────────────────────────────────
ALTER TABLE public.citizen_applications
    ADD COLUMN IF NOT EXISTS correction_requested_by VARCHAR(255);

ALTER TABLE public.citizen_applications
    ADD COLUMN IF NOT EXISTS correction_requested_at TIMESTAMP;

ALTER TABLE public.citizen_applications
    ADD COLUMN IF NOT EXISTS correction_message TEXT;

ALTER TABLE public.citizen_applications
    ADD COLUMN IF NOT EXISTS correction_count INTEGER NOT NULL DEFAULT 0;

-- ── 3. task_note: threaded comments + correction requests ──────────────────────
CREATE TABLE IF NOT EXISTS public.task_note (
    id                     UUID         NOT NULL DEFAULT gen_random_uuid(),
    application_id         UUID         NOT NULL,
    workflow_task_id       UUID,
    author                 VARCHAR(255) NOT NULL,
    author_role            VARCHAR(50),
    body                   TEXT         NOT NULL,
    note_type              VARCHAR(30)  NOT NULL DEFAULT 'COMMENT',
    correction_step        VARCHAR(50),
    created_at             TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT pk_task_note PRIMARY KEY (id),
    CONSTRAINT fk_task_note_application
        FOREIGN KEY (application_id)
        REFERENCES public.citizen_applications (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_task_note_task
        FOREIGN KEY (workflow_task_id)
        REFERENCES public.workflow_task (id)
        ON DELETE SET NULL,
    CONSTRAINT chk_task_note_type
        CHECK (note_type IN ('COMMENT', 'CORRECTION_REQUEST', 'RESUBMISSION', 'SYSTEM'))
);

CREATE INDEX IF NOT EXISTS idx_task_note_application
    ON public.task_note (application_id, created_at);

CREATE INDEX IF NOT EXISTS idx_task_note_task
    ON public.task_note (workflow_task_id);
