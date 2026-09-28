-- V36__custom_workflow_draft.sql
-- Postgres-backed modeler drafts for the custom workflow engine.
--
-- Until now the modeler kept its process list + in-progress BPMN XML in the
-- browser (localStorage), while "Deploy" wrote an immutable, versioned row into
-- custom_wf_definition. This table makes the draft the durable source of truth:
-- a draft is freely editable (and may hold invalid / half-drawn BPMN), and
-- deploying promotes it to a new custom_wf_definition version.
--
--   * one row per modeler "file"; identity is the surrogate id (a process key may
--     legitimately have several drafts, e.g. a duplicate / scratch copy)
--   * bpmn_xml is stored verbatim (NO parse / diagram injection at save time) so
--     an incomplete canvas can still be saved
--   * deployed_definition_id / deployed_version are a denormalised pointer to the
--     most recent successful deploy, so the list can show "Deployed v3" without a
--     join; the FK is nullable and cleared if that definition row is ever removed

CREATE TABLE public.custom_wf_draft (
    id                      BIGSERIAL    NOT NULL,
    definition_key          VARCHAR(255) NOT NULL,
    name                    VARCHAR(255),
    bpmn_xml                TEXT         NOT NULL,
    deployed_definition_id  BIGINT,
    deployed_version        INTEGER,
    created_at              TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_custom_wf_draft PRIMARY KEY (id),
    CONSTRAINT fk_custom_wf_draft_deployed
        FOREIGN KEY (deployed_definition_id)
        REFERENCES public.custom_wf_definition (id) ON DELETE SET NULL
);

CREATE INDEX idx_custom_wf_draft_definition_key
    ON public.custom_wf_draft (definition_key);

CREATE INDEX idx_custom_wf_draft_updated_at
    ON public.custom_wf_draft (updated_at DESC);
