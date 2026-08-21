-- V15__create_workflow_tables.sql
-- Mirrors Camunda engine metadata (definitions, instances, user tasks)
-- so the integration service can serve workflow status without
-- querying Camunda on every request.

CREATE TABLE public.workflow_definition (
    id                      UUID            NOT NULL,
    bpmn_process_id         VARCHAR(255)    NOT NULL,
    process_definition_key  BIGINT          NOT NULL,
    version                 INTEGER         NOT NULL,
    resource_name           VARCHAR(255),
    deployed_at             TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_workflow_definition
        PRIMARY KEY (id),

    CONSTRAINT uq_workflow_definition_key
        UNIQUE (process_definition_key)
);

CREATE INDEX idx_workflow_definition_bpmn_process_id
    ON public.workflow_definition (bpmn_process_id, version);

CREATE TABLE public.workflow_instance (
    id                      UUID            NOT NULL,
    process_instance_key    BIGINT          NOT NULL,
    bpmn_process_id         VARCHAR(255)    NOT NULL,
    process_definition_key  BIGINT          NOT NULL,
    business_key            VARCHAR(255)    NOT NULL,
    correlation_id          UUID,
    citizen_application_id  UUID,
    status                  VARCHAR(30)     NOT NULL DEFAULT 'ACTIVE',
    variables               JSONB           NOT NULL DEFAULT '{}',
    started_at              TIMESTAMP       NOT NULL DEFAULT NOW(),
    ended_at                TIMESTAMP,

    CONSTRAINT pk_workflow_instance
        PRIMARY KEY (id),

    CONSTRAINT uq_workflow_instance_key
        UNIQUE (process_instance_key),

    CONSTRAINT fk_workflow_instance_citizen_app
        FOREIGN KEY (citizen_application_id)
            REFERENCES public.citizen_applications (id)
            ON DELETE SET NULL,

    CONSTRAINT chk_workflow_instance_status
        CHECK (status IN ('ACTIVE', 'COMPLETED', 'TERMINATED', 'INCIDENT'))
);

CREATE INDEX idx_workflow_instance_business_key
    ON public.workflow_instance (business_key);

CREATE INDEX idx_workflow_instance_citizen_app
    ON public.workflow_instance (citizen_application_id);

CREATE TABLE public.workflow_task (
    id                      UUID            NOT NULL,
    user_task_key           BIGINT          NOT NULL,
    process_instance_key    BIGINT          NOT NULL,
    element_id              VARCHAR(255)    NOT NULL,
    task_name               VARCHAR(255),
    business_key            VARCHAR(255)    NOT NULL,
    assignee                VARCHAR(255),
    state                   VARCHAR(30)     NOT NULL DEFAULT 'CREATED',
    created_at              TIMESTAMP       NOT NULL DEFAULT NOW(),
    claimed_at              TIMESTAMP,
    completed_at            TIMESTAMP,

    CONSTRAINT pk_workflow_task
        PRIMARY KEY (id),

    CONSTRAINT uq_workflow_task_key
        UNIQUE (user_task_key),

    CONSTRAINT fk_workflow_task_instance
        FOREIGN KEY (process_instance_key)
            REFERENCES public.workflow_instance (process_instance_key)
            ON DELETE CASCADE,

    CONSTRAINT chk_workflow_task_state
        CHECK (state IN ('CREATED', 'ASSIGNED', 'COMPLETED', 'CANCELED'))
);

CREATE INDEX idx_workflow_task_business_key
    ON public.workflow_task (business_key, state);

CREATE INDEX idx_workflow_task_element
    ON public.workflow_task (business_key, element_id);

CREATE INDEX idx_workflow_task_process_instance
    ON public.workflow_task (process_instance_key);
