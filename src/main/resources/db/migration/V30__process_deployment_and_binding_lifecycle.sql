-- V30: Add deployment status to process definitions and lifecycle status to service bindings

-- Process deployment status: DEPLOYED (engine has it) | ACTIVE (can serve) | RETIRED
ALTER TABLE process_definition_metadata
    ADD COLUMN deployment_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';

-- Binding lifecycle status: DRAFT | ACTIVE | INACTIVE
ALTER TABLE service_workflow_binding
    ADD COLUMN lifecycle_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE';
