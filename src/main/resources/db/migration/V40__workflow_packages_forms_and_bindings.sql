-- V40__workflow_packages_forms_and_bindings.sql
--
-- Implements Part 2 of the "Schema Proposal (APPROVED WITH AMENDMENTS (v3))"
-- section in AGENTS.md: the wf_package bundle/version model, the form
-- catalog, the DMN input bindings, the task role overrides, and the
-- package_id / service_type additions to service_workflow_binding and
-- custom_wf_instance.
--
-- This file is DDL ONLY. Deliberately NOT included here, per the same
-- proposal section:
--
--   * fk_swb_service          (the service_id -> public_service(id) FK)
--   * the REPOINT data step
--   * the DELETE data step
--   * the orphan RAISE EXCEPTION gate
--   * VALIDATE CONSTRAINT fk_swb_service
--
-- Those five are A7 and ship as a LATER migration, because they operate on
-- the pre-existing service_workflow_binding rows that carry synthetic
-- service_ids from WorkflowBindingService.stableServiceId()
-- (UUID.nameUUIDFromBytes). A7's data step first reduces those orphans to
-- zero, and only then can the FK be created and validated. Shipping the FK
-- before the data step would fail the migration outright.
--
-- Consequence of the split, stated so it is not a surprise: until migration B
-- lands, service_workflow_binding.service_id is still unconstrained by any FK
-- to public_service. Only the new package_id FK (fk_swb_package) is enforced
-- here, and it is satisfied trivially because the column is new and NULL on
-- every existing row.
--
-- Everything below is schema only: no data is inserted, updated or deleted,
-- and no existing row is modified.

-- ===========================================================================
-- 1. wf_package  (NEW)
-- ===========================================================================

-- A8: RETIRED supersedes PUBLISHED in place. History is never deleted, so
-- `published_at` stays set on a RETIRED row as the record of when it was live.
CREATE TABLE public.wf_package (
    id            BIGSERIAL    NOT NULL,
    package_key   VARCHAR(255) NOT NULL,
    name          VARCHAR(255),
    version       INTEGER      NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    definition_id BIGINT       NOT NULL,
    published_at  TIMESTAMP,
    created_at    TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_wf_package PRIMARY KEY (id),

    CONSTRAINT fk_wf_package_definition
        FOREIGN KEY (definition_id) REFERENCES public.custom_wf_definition (id)
        ON DELETE RESTRICT,

    -- A8: RETIRED is a third state, not a flag. DRAFT is never-published,
    -- PUBLISHED is current, RETIRED is superseded-but-kept. VARCHAR + CHECK,
    -- no PostgreSQL enum type (Platform Rule 8).
    CONSTRAINT chk_wf_package_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),

    -- version identity: one row per (key, version), forever
    CONSTRAINT uq_wf_package UNIQUE (package_key, version)
);

-- A8: UNIQUE, not a plain index. "One published version of a package" is an
-- invariant the database must refuse to break, not something the publish
-- endpoint has to remember. Publishing a new version is therefore a
-- transaction: RETIRE the old row, then insert the new one.
CREATE UNIQUE INDEX uq_wf_package_published
    ON public.wf_package (package_key)
    WHERE status = 'PUBLISHED';

-- ===========================================================================
-- 2. wf_package_dmn  (NEW, join table)
-- ===========================================================================

-- A DMN may serve several packages, so the relation is genuinely N:M and a
-- join table is required. ON DELETE RESTRICT on the DMN side: a published
-- decision must not be deletable while a package claims it.
CREATE TABLE public.wf_package_dmn (
    package_id BIGINT NOT NULL,
    dmn_id     BIGINT NOT NULL,

    CONSTRAINT pk_wf_package_dmn PRIMARY KEY (package_id, dmn_id),

    CONSTRAINT fk_wf_package_dmn_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE CASCADE,

    CONSTRAINT fk_wf_package_dmn_dmn
        FOREIGN KEY (dmn_id) REFERENCES public.custom_wf_dmn (id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_wf_package_dmn_dmn ON public.wf_package_dmn (dmn_id);

-- ===========================================================================
-- 3. form_definition  (NEW)
-- ===========================================================================

CREATE TABLE public.form_definition (
    id           BIGSERIAL    NOT NULL,
    service_id   UUID         NOT NULL,
    service_type VARCHAR(50)  NULL,
    version      INTEGER      NOT NULL,
    title        VARCHAR(255),
    fields       JSONB        NOT NULL DEFAULT '[]'::jsonb,
    status       VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    created_at   TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_form_definition PRIMARY KEY (id),

    -- A1: service_id is NOT NULL + FK, so no orphan form can exist.
    -- ON DELETE CASCADE (not RESTRICT): the form has no meaning without its
    -- service, and form_definition owns no history worth preserving.
    CONSTRAINT fk_form_definition_service
        FOREIGN KEY (service_id) REFERENCES public.public_service (id)
        ON DELETE CASCADE,

    -- A8: RETIRED matches wf_package.status so a superseded form is retired,
    -- not demoted back to DRAFT.
    CONSTRAINT chk_form_definition_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),

    -- A10: service_type is quoted VARCHAR(50) because that is verbatim the
    -- declared type of public_service_type.type_code (V25:79) - same domain,
    -- so a form can never hold a code the catalog column could not. The CHECK
    -- makes the case canonical, since matching is case-sensitive.
    CONSTRAINT chk_form_definition_type_upper
        CHECK (service_type IS NULL OR service_type = upper(service_type)),

    -- version identity. NULLS NOT DISTINCT is what lets the nullable
    -- service_type participate: it dedupes (service_id, NULL, version), which
    -- a plain UNIQUE would treat as distinct on every insert.
    CONSTRAINT uq_form_definition
        UNIQUE NULLS NOT DISTINCT (service_id, service_type, version)
);

-- A8: exactly one live form per (service, type). A new form version must
-- RETIRE the published one in the same transaction; a second PUBLISHED row is
-- rejected here rather than depending on the publish endpoint to be careful.
-- NULLS NOT DISTINCT is required for the same reason it is on the table
-- constraint above: without it every (service_id, NULL) row is distinct, so a
-- service-wide form could be published any number of times.
CREATE UNIQUE INDEX uq_form_definition_published
    ON public.form_definition (service_id, service_type)
    NULLS NOT DISTINCT
    WHERE status = 'PUBLISHED';

CREATE INDEX idx_form_definition_fields
    ON public.form_definition USING GIN (fields);

CREATE INDEX idx_form_definition_service
    ON public.form_definition (service_id);

-- ===========================================================================
-- 4. wf_dmn_input_binding  (NEW)
-- ===========================================================================

CREATE TABLE public.wf_dmn_input_binding (
    id             BIGSERIAL    NOT NULL,
    package_id     BIGINT       NOT NULL,
    decision_id    VARCHAR(255) NOT NULL,
    input_name     VARCHAR(255) NOT NULL,
    source         VARCHAR(20)  NOT NULL,
    form_field_key VARCHAR(255),
    derived_from   VARCHAR(255),
    derived_map    JSONB,
    constant_value JSONB,

    CONSTRAINT pk_wf_dmn_input_binding PRIMARY KEY (id),

    CONSTRAINT fk_wf_dmn_binding_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE CASCADE,

    CONSTRAINT uq_wf_dmn_input_binding
        UNIQUE (package_id, decision_id, input_name),

    -- A9: ONE total CHECK, closed in both directions. Each arm states which
    -- column is required AND that all three of the other columns are NULL, so
    -- a row cannot smuggle in a second shape. ELSE FALSE rejects an unknown
    -- source, so this CHECK is also the column's domain constraint.
    --
    -- DERIVED requires derived_from AND derived_map: a remap is part of the
    -- shape, not an optional extra. Allowing derived_map NULL made an
    -- identity-mapping indistinguishable from a missing declaration at read
    -- time.
    CONSTRAINT chk_wf_dmn_binding_shape CHECK (
        CASE source
            WHEN 'FORM_FIELD' THEN
                   form_field_key IS NOT NULL
               AND derived_from   IS NULL
               AND derived_map    IS NULL
               AND constant_value IS NULL
            WHEN 'DERIVED' THEN
                   derived_from   IS NOT NULL
               AND derived_map    IS NOT NULL
               AND form_field_key IS NULL
               AND constant_value IS NULL
            WHEN 'CONSTANT' THEN
                   constant_value IS NOT NULL
               AND form_field_key IS NULL
               AND derived_from   IS NULL
               AND derived_map    IS NULL
            ELSE FALSE
        END
    )
);

-- ===========================================================================
-- 5. wf_task_role_override  (NEW)
-- ===========================================================================

-- Row-per-role, not one `role` column: a task is claimable by several groups
-- (candidateGroups="RECEPTIONIST, SUPERVISOR"), and V22:1-6 exists precisely
-- to stop collapsing that to a single required_role.
--
-- No FK on `role`: user_workflow_roles (V19) is a user->role assignment table,
-- not a role registry. A standalone role registry is out of scope.
CREATE TABLE public.wf_task_role_override (
    id          BIGSERIAL    NOT NULL,
    package_id  BIGINT       NOT NULL,
    element_id  VARCHAR(255) NOT NULL,
    role        VARCHAR(100) NOT NULL,
    reason      VARCHAR(255),
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_wf_task_role_override PRIMARY KEY (id),

    CONSTRAINT fk_wf_task_role_override_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE CASCADE,

    CONSTRAINT uq_wf_task_role_override
        UNIQUE (package_id, element_id, role)
);

-- ===========================================================================
-- 6. service_workflow_binding  (ALTER, structural part only)
-- ===========================================================================

-- 6a. new columns. Both nullable: no existing row is touched by this
--     migration, and service_type stays NULL for every service-wide binding.
ALTER TABLE public.service_workflow_binding
    ADD COLUMN package_id   BIGINT      NULL,
    ADD COLUMN service_type VARCHAR(50) NULL;

-- 6b. A6: the two partial uniques are replaced by ONE constraint.
--     The originals were
--       uq_swb_service  (service_id) WHERE service_type IS NULL
--       uq_swb_service_type (service_id, service_type) WHERE service_type IS NOT NULL
--     Neither was expressible as written: a table-level UNIQUE constraint
--     cannot carry a WHERE predicate in Postgres - partial uniqueness is a
--     unique INDEX. As two indexes they were also the wrong shape, since the
--     invariant "one binding per (service, type), where a NULL type is itself
--     a type" is one object, not two disjoint ones.
--     NULLS NOT DISTINCT is load-bearing: a plain UNIQUE (service_id,
--     service_type) treats every NULL as distinct, so the service-wide
--     binding (service_type IS NULL) would dedupe against nothing and the
--     table could accumulate unlimited rows for one service.
--
--     Safe on populated data: the constraint being dropped already guaranteed
--     unique service_id, and every pre-existing row has service_type NULL, so
--     (service_id, NULL) is already unique.
ALTER TABLE public.service_workflow_binding
    DROP CONSTRAINT uq_service_workflow_binding_service;

ALTER TABLE public.service_workflow_binding
    ADD CONSTRAINT uq_swb_service_type
        UNIQUE NULLS NOT DISTINCT (service_id, service_type);

-- 6c. A10: quoted VARCHAR(50) = public_service_type.type_code (V25:79), and the
--     case is canonical because the comparison is case-sensitive.
ALTER TABLE public.service_workflow_binding
    ADD CONSTRAINT chk_swb_service_type_upper
        CHECK (service_type IS NULL OR service_type = upper(service_type));

-- 6d. package routing. ON DELETE RESTRICT: a published package must not vanish
--     while a live service is routed to it. Satisfied trivially on existing
--     rows because package_id is new and NULL everywhere.
ALTER TABLE public.service_workflow_binding
    ADD CONSTRAINT fk_swb_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE RESTRICT;

CREATE INDEX idx_swb_package
    ON public.service_workflow_binding (package_id);

-- NOT HERE, by instruction: fk_swb_service, the REPOINT/DELETE data steps, the
-- orphan gate, and VALIDATE CONSTRAINT. See the file header.

-- ===========================================================================
-- 7. custom_wf_instance  (ALTER)
-- ===========================================================================

-- A2: an instance must record the package it started with, so the DMN set it
-- evaluates against is fixed for the life of the instance (A3).
--
-- NULL is deliberate: custom_wf_instance already holds running and finished
-- rows and none of them has a package. NULL on every pre-existing row, and
-- NULL also means "pre-package instance, resolve decisions the legacy way".
ALTER TABLE public.custom_wf_instance
    ADD COLUMN package_id BIGINT NULL;

ALTER TABLE public.custom_wf_instance
    ADD CONSTRAINT fk_custom_wf_instance_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE RESTRICT;

CREATE INDEX idx_custom_wf_instance_package
    ON public.custom_wf_instance (package_id);
