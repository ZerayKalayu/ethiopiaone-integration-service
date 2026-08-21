-- V16__link_workflow_to_citizen_applications.sql
-- Adds workflow correlation columns to citizen_applications so each
-- application carries its Camunda definition/instance/task references.

ALTER TABLE citizen_applications
    ADD COLUMN workflow_definition_id     UUID,
    ADD COLUMN workflow_instance_id       UUID,
    ADD COLUMN current_workflow_task_id   UUID,
    ADD COLUMN process_definition_key     BIGINT,
    ADD COLUMN process_instance_key       BIGINT,
    ADD COLUMN current_user_task_key      BIGINT,
    ADD COLUMN bpmn_process_id            VARCHAR(255);

ALTER TABLE citizen_applications
    ADD CONSTRAINT fk_citizen_app_workflow_definition
        FOREIGN KEY (workflow_definition_id)
            REFERENCES public.workflow_definition (id)
            ON DELETE SET NULL,
    ADD CONSTRAINT fk_citizen_app_workflow_instance
        FOREIGN KEY (workflow_instance_id)
            REFERENCES public.workflow_instance (id)
            ON DELETE SET NULL,
    ADD CONSTRAINT fk_citizen_app_current_workflow_task
        FOREIGN KEY (current_workflow_task_id)
            REFERENCES public.workflow_task (id)
            ON DELETE SET NULL;

CREATE INDEX idx_citizen_app_process_instance_key
    ON public.citizen_applications (process_instance_key);
