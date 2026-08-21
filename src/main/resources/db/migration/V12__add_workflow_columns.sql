ALTER TABLE citizen_applications
    ADD COLUMN current_workflow_step VARCHAR(50);

ALTER TABLE citizen_applications
    ADD COLUMN assigned_agency VARCHAR(100);

ALTER TABLE citizen_applications
    ADD COLUMN assigned_role VARCHAR(100);

ALTER TABLE citizen_applications
    ADD COLUMN assigned_officer VARCHAR(100);

ALTER TABLE citizen_application_status_histories
    RENAME COLUMN status TO application_status;

ALTER TABLE citizen_application_status_histories
    ADD COLUMN workflow_step VARCHAR(50);

ALTER TABLE citizen_application_status_histories
    ADD COLUMN workflow_outcome VARCHAR(30);