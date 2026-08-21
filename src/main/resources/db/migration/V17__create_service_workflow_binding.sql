-- V17__create_service_workflow_binding.sql
-- Binds a citizen service (as submitted in citizen_applications.service_id)
-- to the Camunda BPMN process that handles its workflow. One service -> one process.

CREATE TABLE public.service_workflow_binding (
    id                       UUID            NOT NULL,
    service_id               UUID            NOT NULL,
    service_name             VARCHAR(255),
    service_category         VARCHAR(100),
    bpmn_process_id          VARCHAR(255)    NOT NULL,
    process_definition_key   BIGINT,
    active                   BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at               TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_service_workflow_binding
        PRIMARY KEY (id),

    CONSTRAINT uq_service_workflow_binding_service
        UNIQUE (service_id)
);

CREATE INDEX idx_service_workflow_binding_category
    ON public.service_workflow_binding (service_category);

-- The application number is the unique business key correlated to a process
-- instance, so it must be unique across submitted applications.
ALTER TABLE public.citizen_applications
    ADD CONSTRAINT uq_citizen_applications_application_number
        UNIQUE (application_number);
