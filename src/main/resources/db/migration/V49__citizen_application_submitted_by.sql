-- V49__citizen_application_submitted_by.sql
-- Records which authenticated user submitted each citizen application so the
-- ServiceFlow UI can scope a CITIZEN to only their own applications.
-- Agency officers and super admins keep seeing the full list.

ALTER TABLE public.citizen_applications
    ADD COLUMN submitted_by VARCHAR(100);

-- Fast lookup for the citizen-scoped list (WHERE submitted_by = :username).
CREATE INDEX idx_citizen_app_submitted_by
    ON public.citizen_applications (submitted_by);

-- Backfill: claim legacy rows for the user whose account email matches the
-- applicant email on the application (case-insensitive). Rows that match no
-- user stay NULL — hidden from citizens, still visible to staff.
UPDATE public.citizen_applications ca
SET submitted_by = matched.username
FROM (
    SELECT DISTINCT ON (LOWER(email))
           username,
           LOWER(email) AS email_lower
    FROM public.user_workflow_roles
    WHERE email IS NOT NULL
      AND email <> ''
    ORDER BY LOWER(email), username
) matched
WHERE ca.submitted_by IS NULL
  AND ca.email IS NOT NULL
  AND LOWER(ca.email) = matched.email_lower;

COMMENT ON COLUMN public.citizen_applications.submitted_by
    IS 'Username (JWT subject) of the authenticated citizen who submitted the '
       'application. NULL for legacy / system-submitted rows — hidden from '
       'citizens, still visible to agency and super-admin staff.';
