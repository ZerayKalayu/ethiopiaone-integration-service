-- Publish the BPMN user-task form binding on the task itself.
--
-- The binding has always been parsed out of <ethio:formDefinition formId="..."/>
-- and persisted to process_definition_metadata.form_id, but nothing served it:
-- no task DTO carried it, so a client could not tell which form a task needed.
-- Resolving it per request from process_definition_metadata would be wrong as
-- well - that table is keyed by (process_definition_key, element_id) and is
-- overwritten on every redeploy of the same key, so a long-running instance
-- would be shown whatever form the newest version declares. Snapshotting the
-- value onto the task row at creation time keeps the binding stable for the
-- life of the instance.
--
-- Nullable: tasks created before this migration, and user tasks with no form
-- bound at all, keep NULL and are served the plain variable input.
ALTER TABLE custom_wf_task
    ADD COLUMN IF NOT EXISTS form_id VARCHAR(255);

COMMENT ON COLUMN custom_wf_task.form_id IS
    'ethio:formDefinition/@formId snapshotted from the deployed BPMN when the task was created';