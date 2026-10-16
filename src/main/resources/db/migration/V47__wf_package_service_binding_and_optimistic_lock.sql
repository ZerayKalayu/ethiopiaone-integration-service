-- V47__wf_package_service_binding_and_optimistic_lock.sql
--
-- The "workflow package" authoring experience (Malam Workflow Modeler):
-- a workflow is one BPMN + one Form + one DMN bound to exactly one catalog
-- service, authored in three tabs and saved atomically.
--
-- Two additions to public.wf_package, both schema only:
--
--   1. service_catalog_id - the one catalog service this package routes.
--      NULL on every pre-existing row (they predate service-bound authoring),
--      and a partial UNIQUE index makes "one live workflow per service" an
--      invariant the database refuses to break rather than one the endpoint
--      has to remember.
--
--   2. lock_version - an optimistic-lock counter for the in-place DRAFT
--      update (PUT /api/v1/packages/{id}). It is deliberately separate from
--      `version` (the business version, e.g. 1, 2, 3): the business version
--      of a DRAFT does not change while the author saves, so it cannot carry
--      a conflict signal.
--
-- No data is inserted, updated or deleted, and no existing row is modified
-- beyond receiving the column defaults.

-- ===========================================================================
-- 1. wf_package.service_catalog_id  (ALTER)
-- ===========================================================================

ALTER TABLE public.wf_package
    ADD COLUMN service_catalog_id UUID NULL;

COMMENT ON COLUMN public.wf_package.service_catalog_id IS
    'The one catalog service this workflow routes; NULL on packages authored before service-bound binding';

-- ON DELETE RESTRICT: a published workflow must not vanish while its service
-- still points at it. Satisfied trivially on existing rows (column is NULL).
ALTER TABLE public.wf_package
    ADD CONSTRAINT fk_wf_package_service
        FOREIGN KEY (service_catalog_id) REFERENCES public.public_service (id)
        ON DELETE RESTRICT;

CREATE INDEX idx_wf_package_service
    ON public.wf_package (service_catalog_id);

-- One active workflow per service: at most one DRAFT or PUBLISHED package for
-- a given service_catalog_id. RETIRED rows are excluded so a superseded
-- version stays in history. Rows with no service (legacy packages) are
-- excluded by the NULL guard, so the constraint does not bind them.
CREATE UNIQUE INDEX uq_wf_package_service_active
    ON public.wf_package (service_catalog_id)
    WHERE service_catalog_id IS NOT NULL AND status <> 'RETIRED';

-- ===========================================================================
-- 2. wf_package.lock_version  (ALTER)
-- ===========================================================================

ALTER TABLE public.wf_package
    ADD COLUMN lock_version BIGINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN public.wf_package.lock_version IS
    'Optimistic-lock counter incremented on each in-place DRAFT save (PUT /api/v1/packages/{id})';
