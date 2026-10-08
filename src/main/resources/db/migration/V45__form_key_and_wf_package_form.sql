-- V45__form_key_and_wf_package_form.sql
--
-- Process Model (AGENTS.md section 45): a package now carries its forms the
-- way it already carries its DMNs, and a form is referenced from BPMN by a
-- stable authored key instead of a numeric row id.
--
-- Two additions, one transaction:
--
--   1. form_definition.form_key - the stable identity a user task's
--      <ethio:formDefinition formKey="..."/> names. Rows created before this
--      migration keep NULL and stay reachable by (service_id, service_type);
--      only new authoring writes a key.
--
--   2. wf_package_form - mirror of wf_package_dmn (V40 section 2), so
--      WfPackageService can promote a package's DRAFT forms on publish.

-- ===========================================================================
-- 1. form_definition.form_key
-- ===========================================================================

ALTER TABLE public.form_definition
    ADD COLUMN form_key VARCHAR(255) NULL;

COMMENT ON COLUMN public.form_definition.form_key IS
    'Stable authored key referenced by ethio:formDefinition/@formKey; NULL on rows authored before V45';

-- Case canonical, matching chk_form_definition_type_upper: matching is
-- case-sensitive at read time, so a typo-cased key would never resolve.
ALTER TABLE public.form_definition
    ADD CONSTRAINT chk_form_definition_form_key_upper
        CHECK (form_key IS NULL OR form_key = upper(form_key));

-- Exactly one PUBLISHED row per key, for GET /api/v1/forms/by-key/{key}.
--
-- Partial (status = 'PUBLISHED') and filtered on form_key IS NOT NULL rather
-- than NULLS NOT DISTINCT: the legacy rows have no key, several services may
-- each publish one, and that is not a conflict - they simply are not
-- reachable by key. Deduping NULLs here would refuse unrelated publishes.
CREATE UNIQUE INDEX uq_form_definition_key_published
    ON public.form_definition (form_key)
    WHERE status = 'PUBLISHED' AND form_key IS NOT NULL;

-- ===========================================================================
-- 2. wf_package_form  (NEW, join table)
-- ===========================================================================

-- A form may serve several packages (same intake form reused by two
-- processes), so N:M. ON DELETE RESTRICT on the form side, matching
-- fk_wf_package_dmn_dmn: a published form must not vanish while a package
-- claims it. ON DELETE CASCADE on the package side, same as the DMN join.
CREATE TABLE public.wf_package_form (
    package_id BIGINT NOT NULL,
    form_id    BIGINT NOT NULL,

    CONSTRAINT pk_wf_package_form PRIMARY KEY (package_id, form_id),

    CONSTRAINT fk_wf_package_form_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE CASCADE,

    CONSTRAINT fk_wf_package_form_form
        FOREIGN KEY (form_id) REFERENCES public.form_definition (id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_wf_package_form_form ON public.wf_package_form (form_id);

-- ===========================================================================
-- 3. custom_wf_task.form_key  (ALTER, mirror of V44's form_id snapshot)
-- ===========================================================================

-- V44 snapshotted formId onto the task so a running instance keeps the binding
-- its definition version had. formKey is snapshotted beside it for the same
-- reason and with the same NULL semantics: user tasks with no form bound, and
-- tasks created before this migration, keep NULL and are served the plain
-- variable input. Resolution at read time is
-- GET /api/v1/forms/by-key/{formKey}, which only ever returns a PUBLISHED row.
ALTER TABLE custom_wf_task
    ADD COLUMN IF NOT EXISTS form_key VARCHAR(255);

COMMENT ON COLUMN custom_wf_task.form_key IS
    'ethio:formDefinition/@formKey snapshotted from the deployed BPMN when the task was created';
