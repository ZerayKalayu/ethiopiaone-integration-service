-- V35__custom_workflow_operate_state.sql
-- Extend the custom workflow engine to Operate-style process-instance state/status
-- transitions:
--   * widen the instance status CHECK to the full lifecycle
--     (ACTIVE / SUSPENDED / INCIDENT / COMPLETED / TERMINATED / CANCELED)
--   * track incident context (element + message) so an INCIDENT state is inspectable
--     and resolvable
--   * add a transition-history table so the UI can replay the full state trace the
--     way Camunda Operate shows instance state changes over time

-- 1) Widen the instance status domain. Postgres cannot ALTER a CHECK constraint
--    in place, so drop and re-create it.
ALTER TABLE public.custom_wf_instance
    DROP CONSTRAINT IF EXISTS chk_custom_wf_instance_status;

ALTER TABLE public.custom_wf_instance
    ADD CONSTRAINT chk_custom_wf_instance_status
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'INCIDENT', 'COMPLETED', 'TERMINATED', 'CANCELED'));

-- 2) Incident context (used while an instance is in INCIDENT state).
ALTER TABLE public.custom_wf_instance
    ADD COLUMN incident_element_id VARCHAR(255),
    ADD COLUMN incident_message    TEXT;

-- 3) Transition-history table (Operate-style instance state trace).
CREATE TABLE public.custom_wf_instance_transition (
    id            BIGSERIAL   NOT NULL,
    instance_key  VARCHAR(64) NOT NULL,
    from_status   VARCHAR(20),
    to_status     VARCHAR(20) NOT NULL,
    transition    VARCHAR(30) NOT NULL,
    element_id    VARCHAR(255),
    message       TEXT,
    occurred_at   TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_custom_wf_instance_transition PRIMARY KEY (id),
    CONSTRAINT fk_custom_wf_instance_transition_instance
        FOREIGN KEY (instance_key) REFERENCES public.custom_wf_instance (instance_key) ON DELETE CASCADE,
    CONSTRAINT chk_custom_wf_instance_transition_status
        CHECK (to_status IN ('ACTIVE', 'SUSPENDED', 'INCIDENT', 'COMPLETED', 'TERMINATED', 'CANCELED'))
);

CREATE INDEX idx_custom_wf_instance_transition_instance
    ON public.custom_wf_instance_transition (instance_key, occurred_at);
