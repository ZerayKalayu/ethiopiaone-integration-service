-- V22__candidate_groups_and_service_type.sql
-- 1. workflow_task: carry the FULL set of engine candidate groups (not just
--    the single required_role). A task may be claimable by several roles
--    (e.g. candidateGroups="RECEPTIONIST, SUPERVISOR").
ALTER TABLE public.workflow_task
    ADD COLUMN candidate_groups VARCHAR(255);

-- 2. citizen_applications: add the service type (the sub-product under a
--    service category), e.g. NEW / RENEWAL / LOST under Passport.
ALTER TABLE public.citizen_applications
    ADD COLUMN service_type VARCHAR(100);

CREATE INDEX idx_citizen_app_service_type
    ON public.citizen_applications (service_type);

-- 3. Reference table of known service types per service category.
CREATE TABLE public.service_type_reference (
    id                  UUID            NOT NULL,
    service_category    VARCHAR(100)    NOT NULL,
    service_type        VARCHAR(100)    NOT NULL,
    label               VARCHAR(255),
    enabled             BOOLEAN         NOT NULL DEFAULT TRUE,
    sort_order          INTEGER         NOT NULL DEFAULT 0,
    created_at          TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_service_type_reference PRIMARY KEY (id),
    CONSTRAINT uq_service_type_reference UNIQUE (service_category, service_type)
);

-- Seed a starter set of service types.
INSERT INTO public.service_type_reference (id, service_category, service_type, label, sort_order) VALUES
    (gen_random_uuid(), 'Immigration', 'NEW',        'New Passport', 10),
    (gen_random_uuid(), 'Immigration', 'RENEWAL',    'Passport Renewal', 20),
    (gen_random_uuid(), 'Immigration', 'LOST',       'Lost Passport', 30),
    (gen_random_uuid(), 'Immigration', 'EMERGENCY',  'Emergency Passport', 40),
    (gen_random_uuid(), 'Immigration', 'DIPLOMATIC', 'Diplomatic Passport', 50),
    (gen_random_uuid(), 'Civil Registration', 'BIRTH_FIRST_ISSUE', 'Birth Certificate (First Issue)', 10),
    (gen_random_uuid(), 'Civil Registration', 'BIRTH_REPLACEMENT', 'Birth Certificate (Replacement)', 20),
    (gen_random_uuid(), 'Civil Registration', 'MARRIAGE_ISSUE',    'Marriage Certificate', 30),
    (gen_random_uuid(), 'Civil Registration', 'DEATH_ISSUE',       'Death Certificate', 40);
