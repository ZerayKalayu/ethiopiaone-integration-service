-- V102: pin the form version an application started with.
--
-- Runtime form resolution is by (service_id, service_type) + formKey, PUBLISHED
-- only (see FormSchemaService.resolvePublishedFormFromDb). That is what makes
-- publishing a new form version take effect immediately for NEW applications.
-- An application already in flight must keep the fields it was filled in, so
-- the form row id and its version are stamped at submit time and the review
-- path reads that exact row instead of re-resolving the live one.
--
-- Both columns are nullable: legacy rows predate the pin and keep resolving
-- through the live form while they are reviewed.
ALTER TABLE public.citizen_applications
    ADD COLUMN IF NOT EXISTS form_definition_id BIGINT,
    ADD COLUMN IF NOT EXISTS form_version INTEGER;
