-- =============================================================================
-- V2__create_integration_schema.sql
-- EthiopiaOne Integration Service — Full Schema
-- Tables : citizen_profiles, service_integrations,
--          service_requests, request_status_history
-- =============================================================================


-- =============================================================================
-- TABLE: citizen_profiles
-- Lightweight citizen representation owned by eo-integration-service.
-- Does NOT duplicate Keycloak auth data.
-- =============================================================================

CREATE TABLE citizen_profiles (
                                                 id                  UUID            NOT NULL,
                                                 keycloak_user_id    VARCHAR(255)    NOT NULL,
                                                 full_name           VARCHAR(255)    NOT NULL,
                                                 national_id         VARCHAR(20)     NOT NULL,
                                                 phone_number        VARCHAR(20)     NOT NULL,
                                                 email               VARCHAR(255)    NOT NULL,
                                                 region              VARCHAR(100)    NOT NULL,
                                                 city                VARCHAR(100)    NOT NULL,
                                                 subcity             VARCHAR(100),
                                                 date_of_birth       DATE            NOT NULL,
                                                 created_at          TIMESTAMP       NOT NULL DEFAULT NOW(),
                                                 updated_at          TIMESTAMP       NOT NULL DEFAULT NOW(),

                                                 CONSTRAINT pk_citizen_profiles
                                                     PRIMARY KEY (id),

                                                 CONSTRAINT uq_citizen_keycloak_user
                                                     UNIQUE (keycloak_user_id),

                                                 CONSTRAINT uq_citizen_national_id
                                                     UNIQUE (national_id),

                                                 CONSTRAINT uq_citizen_email
                                                     UNIQUE (email),

                                                 CONSTRAINT chk_citizen_dob
                                                     CHECK (date_of_birth < CURRENT_DATE)
);

-- Indexes
CREATE INDEX idx_citizen_keycloak_user
    ON citizen_profiles (keycloak_user_id);

CREATE INDEX idx_citizen_national_id
    ON citizen_profiles (national_id);

CREATE INDEX idx_citizen_region
    ON citizen_profiles (region);

COMMENT ON TABLE citizen_profiles
    IS 'Lightweight citizen profiles for agency interaction. '
       'Keycloak handles authentication; this table owns service-facing data.';

-- =============================================================================
-- TABLE: service_integrations
-- Describes HOW to connect to a real government agency backend.
-- One row per government service (logical FK to service-catalog.services).
-- =============================================================================

CREATE TABLE service_integrations (
                                                     id                      UUID                NOT NULL,
                                                     service_id              UUID                NOT NULL,
                                                     agency_name             VARCHAR(255)        NOT NULL,
                                                     agency_code             VARCHAR(20)         NOT NULL,
                                                     enabled                 BOOLEAN             NOT NULL DEFAULT TRUE,
                                                     integration_type        integration_type    NOT NULL,
                                                     base_url                VARCHAR(500)        NOT NULL,
                                                     api_version             VARCHAR(20),
                                                     timeout_seconds         INTEGER             NOT NULL DEFAULT 30,
                                                     content_type            content_type        NOT NULL DEFAULT 'APPLICATION_JSON',
                                                     description             TEXT,
                                                     api_key                 VARCHAR(500),       -- stored encrypted at rest
                                                     api_secret              VARCHAR(500),       -- stored encrypted at rest
                                                     client_id               VARCHAR(255),
                                                     client_secret           VARCHAR(500),       -- stored encrypted at rest
                                                     connection_status       connection_status   NOT NULL DEFAULT 'SIMULATED',
                                                     idempotency_enabled     BOOLEAN             NOT NULL DEFAULT TRUE,
                                                     circuit_breaker_enabled BOOLEAN             NOT NULL DEFAULT TRUE,
                                                     rate_limit              INTEGER             NOT NULL DEFAULT 100,
                                                     cache_ttl_seconds       INTEGER             NOT NULL DEFAULT 300,
                                                     webhook_url             VARCHAR(500),
                                                     webhook_secret          VARCHAR(500),       -- stored encrypted at rest
                                                     simulation_mode         simulation_mode     NOT NULL DEFAULT 'AUTO_APPROVE',
                                                     last_tested_at          TIMESTAMP,
                                                     created_at              TIMESTAMP           NOT NULL DEFAULT NOW(),
                                                     updated_at              TIMESTAMP           NOT NULL DEFAULT NOW(),

                                                     CONSTRAINT pk_service_integrations
                                                         PRIMARY KEY (id),

                                                     CONSTRAINT uq_integration_service_id
                                                         UNIQUE (service_id),

                                                     CONSTRAINT uq_integration_agency_code
                                                         UNIQUE (agency_code),

                                                     CONSTRAINT chk_integration_timeout
                                                         CHECK (timeout_seconds BETWEEN 1 AND 120),

                                                     CONSTRAINT chk_integration_rate_limit
                                                         CHECK (rate_limit >= 1),

                                                     CONSTRAINT chk_integration_cache_ttl
                                                         CHECK (cache_ttl_seconds >= 0),

                                                     CONSTRAINT chk_integration_base_url
                                                         CHECK (base_url ~ '^https?://')
    );

-- Indexes
CREATE INDEX idx_integration_service_id
    ON service_integrations (service_id);

CREATE INDEX idx_integration_agency_code
    ON service_integrations (agency_code);

CREATE INDEX idx_integration_enabled
    ON service_integrations (enabled);

CREATE INDEX idx_integration_type
    ON service_integrations (integration_type);

COMMENT ON TABLE service_integrations
    IS 'Adapter configuration for each government agency backend. '
       'Sensitive fields (api_key, api_secret, client_secret, webhook_secret) '
       'must be encrypted at rest via application-level encryption.';

-- =============================================================================
-- TABLE: service_requests
-- A citizen formal request for a government service.
-- Tracks the full lifecycle from submission to resolution.
-- =============================================================================

CREATE TABLE service_requests (
                                                 id                          UUID            NOT NULL,
                                                 citizen_profile_id          UUID            NOT NULL,
                                                 service_id                  UUID            NOT NULL,
                                                 service_integration_id      UUID            NOT NULL,
                                                 reference_number            VARCHAR(30)     NOT NULL,
                                                 status                      request_status  NOT NULL DEFAULT 'SUBMITTED',
                                                 submission_payload          JSONB           NOT NULL DEFAULT '{}',
                                                 agency_response             JSONB,
                                                 rejection_reason            TEXT,
                                                 submitted_at                TIMESTAMP       NOT NULL DEFAULT NOW(),
                                                 resolved_at                 TIMESTAMP,
                                                 estimated_completion_date   TIMESTAMP,

                                                 CONSTRAINT pk_service_requests
                                                     PRIMARY KEY (id),

                                                 CONSTRAINT uq_service_request_reference
                                                     UNIQUE (reference_number),

                                                 CONSTRAINT fk_request_citizen_profile
                                                     FOREIGN KEY (citizen_profile_id)
                                                         REFERENCES citizen_profiles (id)
                                                         ON DELETE RESTRICT,

                                                 CONSTRAINT fk_request_service_integration
                                                     FOREIGN KEY (service_integration_id)
                                                         REFERENCES service_integrations (id)
                                                         ON DELETE RESTRICT,

                                                 CONSTRAINT chk_request_resolved_after_submitted
                                                     CHECK (resolved_at IS NULL OR resolved_at >= submitted_at),

                                                 CONSTRAINT chk_request_completion_after_submitted
                                                     CHECK (estimated_completion_date IS NULL
                                                         OR estimated_completion_date >= submitted_at)
);

-- Indexes
CREATE INDEX idx_request_citizen_profile
    ON service_requests (citizen_profile_id);

CREATE INDEX idx_request_service_id
    ON service_requests (service_id);

CREATE INDEX idx_request_integration_id
    ON service_requests (service_integration_id);

CREATE INDEX idx_request_status
    ON service_requests (status);

CREATE INDEX idx_request_reference_number
    ON service_requests (reference_number);

CREATE INDEX idx_request_submitted_at
    ON service_requests (submitted_at DESC);

-- GIN index for JSONB payload querying
CREATE INDEX idx_request_submission_payload
    ON service_requests USING GIN (submission_payload);

CREATE INDEX idx_request_agency_response
    ON service_requests USING GIN (agency_response)
    WHERE agency_response IS NOT NULL;

COMMENT ON TABLE service_requests
    IS 'Citizen service requests tracking full lifecycle. '
       'service_id is a logical reference to service-catalog — no cross-DB FK.';

-- =============================================================================
-- TABLE: request_status_history
-- Immutable audit log of every applicationStatus transition on a service_request.
-- Append-only — no updates or deletes ever.
-- =============================================================================

CREATE TABLE request_status_history (
                                                       id                  UUID            NOT NULL,
                                                       service_request_id  UUID            NOT NULL,
                                                       from_status         request_status,           -- NULL for initial SUBMITTED entry
                                                       to_status           request_status  NOT NULL,
                                                       changed_by          VARCHAR(255)    NOT NULL,  -- Keycloak userId or 'SYSTEM'
                                                       note                TEXT,
                                                       changed_at          TIMESTAMP       NOT NULL DEFAULT NOW(),

                                                       CONSTRAINT pk_request_status_history
                                                           PRIMARY KEY (id),

                                                       CONSTRAINT fk_history_service_request
                                                           FOREIGN KEY (service_request_id)
                                                               REFERENCES service_requests (id)
                                                               ON DELETE CASCADE,

                                                       CONSTRAINT chk_history_status_transition
                                                           CHECK (from_status IS NULL OR from_status <> to_status)
);

-- Indexes
CREATE INDEX idx_history_service_request_id
    ON request_status_history (service_request_id);

CREATE INDEX idx_history_changed_at
    ON request_status_history (changed_at DESC);

CREATE INDEX idx_history_changed_by
    ON request_status_history (changed_by);

CREATE INDEX idx_history_to_status
    ON request_status_history (to_status);

COMMENT ON TABLE request_status_history
    IS 'Immutable audit trail. Every applicationStatus transition is recorded here. '
       'No UPDATE or DELETE should ever be issued against this table.';

-- =============================================================================
-- TRIGGERS: auto-update updated_at
-- =============================================================================

CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_citizen_profiles_updated_at
    BEFORE UPDATE ON citizen_profiles
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER trg_service_integrations_updated_at
    BEFORE UPDATE ON service_integrations
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();