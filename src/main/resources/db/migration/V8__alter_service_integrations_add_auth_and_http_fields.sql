-- =============================================================================
-- V8__refactor_service_integrations.sql
-- EthiopiaOne Integration Service — ALIGN WITH DOMAIN MODEL
-- All enums converted to VARCHAR
-- Removed obsolete fields: service_id, agency_name, agency_code, simulation_mode
-- =============================================================================

-- =========================
-- ENUM: authentication_type (kept for reference only, not used as DB type)
-- =========================
DO $$
BEGIN
CREATE TYPE authentication_type AS ENUM (
        'NONE',
        'API_KEY',
        'BASIC',
        'OAUTH2',
        'BEARER'
    );
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

-- =============================================================================
-- STEP 1: DROP OBSOLETE COLUMNS (NOT IN DOMAIN MODEL)
-- =============================================================================

ALTER TABLE service_integrations
DROP COLUMN IF EXISTS service_id;

ALTER TABLE service_integrations
DROP COLUMN IF EXISTS agency_name;

ALTER TABLE service_integrations
DROP COLUMN IF EXISTS agency_code;

ALTER TABLE service_integrations
DROP COLUMN IF EXISTS simulation_mode;

-- =============================================================================
-- STEP 2: CONVERT ENUM COLUMNS TO VARCHAR (SAFE MIGRATION)
-- =============================================================================

-- integration_type
ALTER TABLE service_integrations
ALTER COLUMN integration_type TYPE VARCHAR(30)
USING integration_type::text;

-- content_type
ALTER TABLE service_integrations
ALTER COLUMN content_type TYPE VARCHAR(50)
USING content_type::text;

-- connection_status
ALTER TABLE service_integrations
ALTER COLUMN connection_status TYPE VARCHAR(30)
USING connection_status::text;

-- =============================================================================
-- STEP 3: ADD MISSING DOMAIN MODEL COLUMNS
-- =============================================================================

-- Authentication
ALTER TABLE service_integrations
    ADD COLUMN auth_type VARCHAR(30) NOT NULL DEFAULT 'NONE';

ALTER TABLE service_integrations
    ADD COLUMN token_url VARCHAR(500);

ALTER TABLE service_integrations
    ADD COLUMN username VARCHAR(255);

ALTER TABLE service_integrations
    ADD COLUMN password VARCHAR(500);

ALTER TABLE service_integrations
    ADD COLUMN scope VARCHAR(255);

ALTER TABLE service_integrations
    ADD COLUMN audience VARCHAR(255);

-- HTTP Configuration
ALTER TABLE service_integrations
    ADD COLUMN http_method VARCHAR(10);

ALTER TABLE service_integrations
    ADD COLUMN destination_path VARCHAR(500);

ALTER TABLE service_integrations
    ADD COLUMN payload_template TEXT;

ALTER TABLE service_integrations
    ADD COLUMN headers_json TEXT;

-- =============================================================================
-- STEP 4: CLEANUP UNUSED CONSTRAINTS / INDEXES
-- =============================================================================

DROP INDEX IF EXISTS idx_integration_service_id;
DROP INDEX IF EXISTS idx_integration_agency_code;

ALTER TABLE service_integrations
DROP CONSTRAINT IF EXISTS uq_integration_service_id;

ALTER TABLE service_integrations
DROP CONSTRAINT IF EXISTS uq_integration_agency_code;

-- =============================================================================
-- STEP 5: DOCUMENTATION ONLY (NO SCHEMA IMPACT)
-- =============================================================================

COMMENT ON TABLE service_integrations
IS 'Refactored to match ServiceIntegration domain model.
All enums are stored as VARCHAR for JPA compatibility.
No direct service-catalog coupling.';

-- =============================================================================
-- END V8
-- =============================================================================