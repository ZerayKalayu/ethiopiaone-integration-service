-- V105__create_custom_wf_task_history.sql
-- Auditable history of custom-engine user-task completions: who completed a
-- task, when, and which values were submitted. Stored as a separate append-only
-- table so a task's completion can be inspected without mutating the task row
-- or the original citizen application formData.

CREATE TABLE custom_wf_task_history (

    history_id      UUID PRIMARY KEY,

    task_id         BIGINT NOT NULL,

    instance_key    VARCHAR(64) NOT NULL,

    element_id      VARCHAR(255) NOT NULL,

    task_name       VARCHAR(255),

    business_key    VARCHAR(255),

    form_key        VARCHAR(255),

    completed_by    VARCHAR(100) NOT NULL,

    completed_at    TIMESTAMP NOT NULL,

    variables       JSONB NOT NULL DEFAULT '{}',

    recorded_at     TIMESTAMP NOT NULL DEFAULT NOW()

);

CREATE INDEX idx_custom_wf_task_history_task
    ON custom_wf_task_history (task_id);

CREATE INDEX idx_custom_wf_task_history_instance
    ON custom_wf_task_history (instance_key);

CREATE INDEX idx_custom_wf_task_history_business_key
    ON custom_wf_task_history (business_key);
