-- V38__custom_wf_task_priority.sql
-- Camunda-style 0-100 task priority for the custom engine's Tasklist.
-- Higher = more urgent. Bands: 0-25 Low, 26-50 Medium, 51-75 High, 76-100 Critical.
-- Default 50 (Camunda's default = Medium). Existing rows backfill to 50.
-- Equal priority tasks run FIFO by created_at.

ALTER TABLE public.custom_wf_task
    ADD COLUMN priority INTEGER NOT NULL DEFAULT 50;

COMMENT ON COLUMN public.custom_wf_task.priority IS
    '0-100 urgency (higher first), seeded from candidateGroups at task creation; FIFO within equal priority';
