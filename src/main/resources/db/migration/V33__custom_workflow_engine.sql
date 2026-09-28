-- V33__custom_workflow_engine.sql
-- Isolated custom workflow engine (no Camunda). All engine state lives in
-- custom_wf_* tables. Existing Camunda-related tables (workflow_definition,
-- workflow_instance, workflow_task, citizen_applications, ...) are untouched.
-- Reversible: drop these 4 tables + delete the flyway history row = engine
-- removed, Camunda flows unaffected.

CREATE TABLE public.custom_wf_definition (
    id                BIGSERIAL   NOT NULL,
    definition_key    VARCHAR(255) NOT NULL,
    name              VARCHAR(255),
    version           INTEGER     NOT NULL,
    bpmn_xml          TEXT        NOT NULL,
    active            BOOLEAN     NOT NULL DEFAULT TRUE,
    deployed_at       TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_custom_wf_definition PRIMARY KEY (id),
    CONSTRAINT uq_custom_wf_definition UNIQUE (definition_key, version)
);

CREATE INDEX idx_custom_wf_definition_key
    ON public.custom_wf_definition (definition_key, active);

CREATE TABLE public.custom_wf_instance (
    id                  BIGSERIAL   NOT NULL,
    instance_key        VARCHAR(64) NOT NULL,
    definition_id       BIGINT      NOT NULL,
    definition_key      VARCHAR(255) NOT NULL,
    definition_version  INTEGER     NOT NULL,
    business_key        VARCHAR(255),
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    variables           JSONB       NOT NULL DEFAULT '{}',
    started_at          TIMESTAMP   NOT NULL DEFAULT NOW(),
    ended_at            TIMESTAMP,

    CONSTRAINT pk_custom_wf_instance PRIMARY KEY (id),
    CONSTRAINT uq_custom_wf_instance_key UNIQUE (instance_key),
    CONSTRAINT chk_custom_wf_instance_status
        CHECK (status IN ('ACTIVE', 'COMPLETED', 'TERMINATED'))
);

CREATE INDEX idx_custom_wf_instance_status
    ON public.custom_wf_instance (status);

CREATE TABLE public.custom_wf_token (
    id               BIGSERIAL    NOT NULL,
    instance_key     VARCHAR(64)  NOT NULL,
    element_id       VARCHAR(255) NOT NULL,
    element_type     VARCHAR(30)  NOT NULL,
    task_name        VARCHAR(255),
    candidate_groups VARCHAR(255),
    job_type         VARCHAR(255),
    state            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    branch_id        VARCHAR(255),
    arrived_at       TIMESTAMP    NOT NULL DEFAULT NOW(),
    completed_at     TIMESTAMP,

    CONSTRAINT pk_custom_wf_token PRIMARY KEY (id),
    CONSTRAINT chk_custom_wf_token_state
        CHECK (state IN ('ACTIVE', 'COMPLETED', 'CANCELED'))
);

CREATE INDEX idx_custom_wf_token_instance
    ON public.custom_wf_token (instance_key, state);

CREATE TABLE public.custom_wf_task (
    id               BIGSERIAL    NOT NULL,
    instance_key     VARCHAR(64)  NOT NULL,
    token_id         BIGINT       NOT NULL,
    element_id       VARCHAR(255) NOT NULL,
    task_name        VARCHAR(255),
    candidate_groups VARCHAR(255),
    assignee         VARCHAR(255),
    state            VARCHAR(20)  NOT NULL DEFAULT 'CREATED',
    created_at       TIMESTAMP    NOT NULL DEFAULT NOW(),
    claimed_at       TIMESTAMP,
    completed_at     TIMESTAMP,

    CONSTRAINT pk_custom_wf_task PRIMARY KEY (id),
    CONSTRAINT fk_custom_wf_task_token
        FOREIGN KEY (token_id) REFERENCES public.custom_wf_token (id) ON DELETE CASCADE,
    CONSTRAINT chk_custom_wf_task_state
        CHECK (state IN ('CREATED', 'ASSIGNED', 'COMPLETED', 'CANCELED'))
);

CREATE INDEX idx_custom_wf_task_instance
    ON public.custom_wf_task (instance_key, state);