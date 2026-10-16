-- V48__wf_package_one_draft_and_published_per_service.sql
--
-- Editing a PUBLISHED workflow package (Malam Workflow Modeler, "Open Package
-- from Server…"). Before this migration a service could have at most one
-- non-RETIRED package (uq_wf_package_service_active), which made a PUBLISHED
-- package impossible to supersede from the modeler: createDraft refused because
-- the service already had an active package, and updateDraft refused because the
-- incumbent was not a DRAFT. The only way to author the next version was to
-- retire the live one first, which left the service unroutable in the meantime.
--
-- The intended versioning story is the one publish() already implements: a new
-- DRAFT is authored alongside the live PUBLISHED version and, when published,
-- retires the incumbent of the same package_key in one transaction. That needs
-- the database to allow exactly one DRAFT plus one PUBLISHED row per service,
-- so the single "active" index is split into one index per live status:
--
--   * uq_wf_package_service_published - at most one PUBLISHED per service
--   * uq_wf_package_service_draft     - at most one DRAFT per service
--
-- RETIRED rows stay excluded from both (they are history), and NULL service rows
-- (legacy packages) are excluded by the NULL guard, exactly as before.
--
-- No data is inserted, updated or deleted, and no existing row is modified.

DROP INDEX IF EXISTS public.uq_wf_package_service_active;

-- One live workflow per service: at most one PUBLISHED row. This is the row the
-- runtime routes to.
CREATE UNIQUE INDEX uq_wf_package_service_published
    ON public.wf_package (service_catalog_id)
    WHERE service_catalog_id IS NOT NULL AND status = 'PUBLISHED';

-- At most one in-progress DRAFT per service. This is what lets the next version
-- of a live workflow be authored without retiring the served one first
-- (createVersionDraft), so a service never has a window with no routable
-- workflow.
CREATE UNIQUE INDEX uq_wf_package_service_draft
    ON public.wf_package (service_catalog_id)
    WHERE service_catalog_id IS NOT NULL AND status = 'DRAFT';

COMMENT ON INDEX public.uq_wf_package_service_published IS
    'At most one PUBLISHED workflow package per catalog service (replaces uq_wf_package_service_active, V48)';

COMMENT ON INDEX public.uq_wf_package_service_draft IS
    'At most one DRAFT workflow package per catalog service (V48); lets a live version be superseded without a downtime window';
