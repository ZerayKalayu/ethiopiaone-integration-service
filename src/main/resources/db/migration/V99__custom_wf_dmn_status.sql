-- V99: DRAFT/PUBLISHED/RETIRED lifecycle for custom_wf_dmn (mirrors form_definition).
ALTER TABLE public.custom_wf_dmn
    ADD COLUMN IF NOT EXISTS status VARCHAR(16) NOT NULL DEFAULT 'PUBLISHED';

UPDATE public.custom_wf_dmn
SET status = CASE WHEN active THEN 'PUBLISHED' ELSE 'RETIRED' END
WHERE status = 'PUBLISHED' AND NOT active;

-- Safe cleanup: keep only the latest PUBLISHED row per dmn_key (retire the rest).
WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (PARTITION BY dmn_key ORDER BY deployed_at DESC, version DESC) AS rn
    FROM public.custom_wf_dmn
    WHERE status = 'PUBLISHED'
)
UPDATE public.custom_wf_dmn d
SET status = 'RETIRED', active = FALSE
FROM ranked r
WHERE d.id = r.id AND r.rn > 1;

-- At most one PUBLISHED and at most one DRAFT per decision key.
CREATE UNIQUE INDEX IF NOT EXISTS uq_custom_wf_dmn_key_published
    ON public.custom_wf_dmn (dmn_key) WHERE status = 'PUBLISHED';

CREATE UNIQUE INDEX IF NOT EXISTS uq_custom_wf_dmn_key_draft
    ON public.custom_wf_dmn (dmn_key) WHERE status = 'DRAFT';

ALTER TABLE public.custom_wf_dmn
    ADD CONSTRAINT chk_custom_wf_dmn_status
    CHECK (status IN ('DRAFT','PUBLISHED','RETIRED'));
