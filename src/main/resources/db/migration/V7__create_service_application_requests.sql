-- V7__create_service_application_requests.sql

CREATE TABLE public.service_application_requests (
    -- Hibernate row-identity plumbing only.
    -- Never exposed in the domain model or any API response.
                                                     internal_id          UUID                NOT NULL,

                                                     personal_info         JSONB               NOT NULL,
                                                     service_details        JSONB               NOT NULL,
                                                     attached_documents     JSONB               NOT NULL,

                                                     payment_reference      VARCHAR(255)        NOT NULL,
                                                     payment_amount          NUMERIC(15,2)       NOT NULL,
                                                     payment_date             TIMESTAMP           NOT NULL,

    -- Plain VARCHAR — NOT a custom PostgreSQL enum type.
    -- Java side remains a real PaymentStatus enum via
    -- @Enumerated(EnumType.STRING). CHECK constraint enforces
    -- valid values without any Hibernate casting issues.
                                                     payment_status            VARCHAR(20)         NOT NULL DEFAULT 'PENDING',

                                                     created_at                TIMESTAMP           NOT NULL DEFAULT NOW(),

                                                     CONSTRAINT pk_service_application_requests
                                                         PRIMARY KEY (internal_id),

                                                     CONSTRAINT chk_payment_status
                                                         CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED'))
);

-- GIN index covers nationalId AND tinNumber lookups
-- (both fields live inside personal_info JSONB)
CREATE INDEX idx_service_app_personal_info
    ON public.service_application_requests USING GIN (personal_info);

-- B-tree index for fast exact-match on payment_reference
CREATE INDEX idx_service_app_payment_reference
    ON public.service_application_requests (payment_reference);

COMMENT ON TABLE public.service_application_requests
    IS 'Flat, standalone log of citizen government service applications. '
       'No FK relationships. internal_id is Hibernate plumbing only — '
       'the domain model never exposes it.';

COMMENT ON COLUMN public.service_application_requests.personal_info
    IS 'JSONB: fullName, nationalId, phoneNumber, email, region, city, '
       'subcity, tinNumber. Queryable via GIN index, e.g. '
       'personal_info ->> ''tinNumber''';

COMMENT ON COLUMN public.service_application_requests.service_details
    IS 'JSONB, shape varies per government service. Business license: '
       'businessName, businessType, businessAddress, businessCategory, '
       'estimatedCapital, numberOfEmployees';

COMMENT ON COLUMN public.service_application_requests.payment_status
    IS 'Plain VARCHAR with CHECK constraint. Maps to Java PaymentStatus '
       'enum via @Enumerated(EnumType.STRING) — no custom PG enum type.';