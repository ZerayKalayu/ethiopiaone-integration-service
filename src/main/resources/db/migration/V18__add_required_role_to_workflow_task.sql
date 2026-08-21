-- V18__add_required_role_to_workflow_task.sql
-- Adds required_role column so each user task carries its authorization
-- requirement. The integration service uses this to filter the worklist
-- by the logged-in user's workflow roles.

ALTER TABLE public.workflow_task
    ADD COLUMN required_role VARCHAR(50);

CREATE INDEX idx_workflow_task_required_role
    ON public.workflow_task (required_role);
