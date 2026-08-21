-- V10__create_citizen_applications.sql

CREATE TABLE public.citizen_applications (

    -- Internal Hibernate row identity ONLY.
    -- Never exposed in domain model or API responses.
                                             internal_id             UUID            NOT NULL,

    -- Service identification (real typed columns — fast B-tree lookup)
                                             service_id              UUID            NOT NULL,
                                             service_name            VARCHAR(255)    NOT NULL,
                                             service_category        VARCHAR(100)    NOT NULL,

    -- Applicant core identity (real typed columns — directly queryable)
                                             full_name               VARCHAR(255)    NOT NULL,
                                             phone_number            VARCHAR(20)     NOT NULL,
                                             email                   VARCHAR(255)    NOT NULL,
                                             region                  VARCHAR(100)    NOT NULL,

    -- Extended applicant identity (JSONB — less-queried, GIN indexed)
    -- Contains: fatherName, grandfatherName, dateOfBirth, gender,
    --           nationality, zone, woreda, kebele, houseNumber
                                             applicant_info          JSONB           NOT NULL,

    -- Generic service-specific form data (JSONB — shape varies per service)
                                             service_form_data        JSONB           NOT NULL DEFAULT '{}',

    -- Document references (JSONB array — MVP simplicity)
    -- Each entry: { id, originalFileName, contentType, size, storageUrl }
                                             uploaded_documents       JSONB           NOT NULL DEFAULT '[]',

    -- Application lifecycle
                                             reference_number         VARCHAR(30)     NOT NULL,

    -- Plain VARCHAR — NOT a custom PG enum type.
    -- Java: @Enumerated(EnumType.STRING), no columnDefinition override.
    -- CHECK constraint enforces valid values without casting issues.
                                             application_status       VARCHAR(20)     NOT NULL DEFAULT 'RECEIVED',

                                             submitted_at             TIMESTAMP       NOT NULL DEFAULT NOW(),
                                             updated_at               TIMESTAMP       NOT NULL DEFAULT NOW(),

                                             CONSTRAINT pk_citizen_applications
                                                 PRIMARY KEY (internal_id),

                                             CONSTRAINT uq_citizen_app_reference_number
                                                 UNIQUE (reference_number),

                                             CONSTRAINT chk_application_status
                                                 CHECK (application_status IN (
                                                                               'RECEIVED', 'UNDER_REVIEW', 'APPROVED',
                                                                               'REJECTED', 'COMPLETED', 'CANCELLED'
                                                     ))
);

-- ── Indexes ───────────────────────────────────────────────────────────────────

-- Fast lookup by applicationNumber (citizen polls their own applicationStatus)
CREATE INDEX idx_citizen_app_reference_number
    ON public.citizen_applications (reference_number);

-- Fast lookup by serviceId (agency views all apps for a service)
CREATE INDEX idx_citizen_app_service_id
    ON public.citizen_applications (service_id);

-- Fast lookup by email (real column — B-tree)
CREATE INDEX idx_citizen_app_email
    ON public.citizen_applications (email);

-- Fast lookup by phone (real column — B-tree)
CREATE INDEX idx_citizen_app_phone
    ON public.citizen_applications (phone_number);

-- Fast lookup by applicationStatus (agency views RECEIVED, UNDER_REVIEW etc.)
CREATE INDEX idx_citizen_app_status
    ON public.citizen_applications (application_status);

-- GIN index for extended applicant_info JSONB queries
-- (fatherName, woreda, kebele etc.)
CREATE INDEX idx_citizen_app_applicant_info
    ON public.citizen_applications USING GIN (applicant_info);

-- GIN index for service_form_data queries
CREATE INDEX idx_citizen_app_service_form_data
    ON public.citizen_applications USING GIN (service_form_data);

-- updated_at trigger function
CREATE OR REPLACE FUNCTION public.set_citizen_app_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_citizen_applications_updated_at
    BEFORE UPDATE ON public.citizen_applications
    FOR EACH ROW EXECUTE FUNCTION public.set_citizen_app_updated_at();

COMMENT ON TABLE public.citizen_applications
    IS 'Citizen government service applications received from citizen-service. '
       'internal_id is Hibernate plumbing — never exposed in API responses. '
       'applicationNumber is the citizen-facing identifier for applicationStatus polling.';

COMMENT ON COLUMN public.citizen_applications.applicant_info
    IS 'JSONB: fatherName, grandfatherName, dateOfBirth, gender, '
       'nationality, zone, woreda, kebele, houseNumber';

COMMENT ON COLUMN public.citizen_applications.service_form_data
    IS 'JSONB: generic, shape varies per serviceId. '
       'Trade license: businessName, businessType, capitalAmount... '
       'Passport: passportType, travelPurpose... '
       'Tax: taxType, registrationYear...';

COMMENT ON COLUMN public.citizen_applications.application_status
    IS 'Plain VARCHAR with CHECK constraint. Maps to ApplicationStatus enum '
       'via @Enumerated(EnumType.STRING) — no custom PG enum type.';