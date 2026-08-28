-- V23__process_definition_metadata.sql
-- Captures per-user-task metadata discovered from a deployed BPMN model at
-- deploy time. Allows the engine to resolve task names and candidate roles
-- from the process model itself rather than hand-maintained YAML maps.
-- Passport has no rows here and keeps falling back to the YAML config, so this
-- is fully additive.
CREATE TABLE public.process_definition_metadata (
    id                      BIGSERIAL       PRIMARY KEY,
    bpmn_process_id         VARCHAR(255)    NOT NULL,
    version                 INTEGER         NOT NULL,
    process_definition_key  BIGINT          NOT NULL,
    element_id              VARCHAR(255)    NOT NULL,
    task_name               VARCHAR(255),
    candidate_groups        VARCHAR(1024),
    form_id                 VARCHAR(255),
    resource_name           VARCHAR(512),
    org_id                  VARCHAR(100),
    deployed_at             TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_process_definition_metadata_element
        UNIQUE (process_definition_key, element_id)
);

CREATE INDEX idx_pdm_bpmn_process_id
    ON public.process_definition_metadata (bpmn_process_id);
CREATE INDEX idx_pdm_element_id
    ON public.process_definition_metadata (element_id);
