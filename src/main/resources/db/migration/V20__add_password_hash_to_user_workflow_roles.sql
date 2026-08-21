-- V20: Add password_hash to user_workflow_roles for local password authentication.
-- All seeded users get a bcrypt hash of the default password 'Passw0rd!'.

ALTER TABLE public.user_workflow_roles
    ADD COLUMN password_hash VARCHAR(255);

-- Backfill all existing rows with bcrypt hash of 'Passw0rd!'
UPDATE public.user_workflow_roles
SET password_hash = '$2a$12$jBICdeimMxHzJLuW7ca25eshTjkCp/zM5wcQuTmqsLhbMVTxMdsO.';

-- Make NOT NULL after backfill
ALTER TABLE public.user_workflow_roles
    ALTER COLUMN password_hash SET NOT NULL;
