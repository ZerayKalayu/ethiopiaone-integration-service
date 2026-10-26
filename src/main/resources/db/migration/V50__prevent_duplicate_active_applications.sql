-- V50__prevent_duplicate_active_applications.sql
-- Prevent double submission of citizen applications for the same applicant and service while active.

-- 1. Cancel duplicate active tasks and instances from previous duplicate submissions
WITH ranked_apps AS (
    SELECT id, application_number, custom_instance_key,
           ROW_NUMBER() OVER (
               PARTITION BY service_id, COALESCE(service_type, ''), LOWER(TRIM(full_name)), phone_number
               ORDER BY submitted_at ASC, id ASC
           ) as rn
    FROM citizen_applications
    WHERE application_status IN ('SUBMITTED', 'RECEIVED', 'UNDER_REVIEW', 'INFORMATION_REQUESTED')
      AND full_name IS NOT NULL AND phone_number IS NOT NULL
)
UPDATE custom_wf_task
SET state = 'CANCELED'
WHERE instance_key IN (
    SELECT custom_instance_key FROM ranked_apps WHERE rn > 1 AND custom_instance_key IS NOT NULL
) AND state IN ('CREATED', 'ASSIGNED');

WITH ranked_apps AS (
    SELECT id, application_number, custom_instance_key,
           ROW_NUMBER() OVER (
               PARTITION BY service_id, COALESCE(service_type, ''), LOWER(TRIM(full_name)), phone_number
               ORDER BY submitted_at ASC, id ASC
           ) as rn
    FROM citizen_applications
    WHERE application_status IN ('SUBMITTED', 'RECEIVED', 'UNDER_REVIEW', 'INFORMATION_REQUESTED')
      AND full_name IS NOT NULL AND phone_number IS NOT NULL
)
UPDATE custom_wf_instance
SET status = 'CANCELED', ended_at = NOW()
WHERE instance_key IN (
    SELECT custom_instance_key FROM ranked_apps WHERE rn > 1 AND custom_instance_key IS NOT NULL
) AND status = 'ACTIVE';

-- 2. Cancel duplicate active application records, keeping the earliest one
WITH ranked_apps AS (
    SELECT id, application_number,
           ROW_NUMBER() OVER (
               PARTITION BY service_id, COALESCE(service_type, ''), LOWER(TRIM(full_name)), phone_number
               ORDER BY submitted_at ASC, id ASC
           ) as rn
    FROM citizen_applications
    WHERE application_status IN ('SUBMITTED', 'RECEIVED', 'UNDER_REVIEW', 'INFORMATION_REQUESTED')
      AND full_name IS NOT NULL AND phone_number IS NOT NULL
)
UPDATE citizen_applications
SET application_status = 'CANCELLED',
    review_comment = 'Auto-cancelled as duplicate submission in V50 migration',
    updated_at = NOW()
WHERE id IN (
    SELECT id FROM ranked_apps WHERE rn > 1
);

-- 3. Enforce uniqueness: only one active application allowed per (service, service_type, applicant_name, applicant_phone)
CREATE UNIQUE INDEX IF NOT EXISTS uq_citizen_app_active_submission
ON citizen_applications (
    service_id,
    COALESCE(service_type, ''),
    LOWER(TRIM(full_name)),
    phone_number
)
WHERE application_status IN ('SUBMITTED', 'RECEIVED', 'UNDER_REVIEW', 'INFORMATION_REQUESTED')
  AND full_name IS NOT NULL AND phone_number IS NOT NULL;
