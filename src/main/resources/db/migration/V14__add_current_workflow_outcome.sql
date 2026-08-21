ALTER TABLE citizen_applications
    ADD COLUMN current_workflow_outcome VARCHAR(50);

UPDATE citizen_applications
SET current_workflow_outcome = 'STARTED'
WHERE current_workflow_outcome IS NULL;
