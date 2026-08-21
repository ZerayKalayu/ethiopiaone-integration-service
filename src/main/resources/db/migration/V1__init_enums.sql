-- =========================
-- ENUM: integration_type
-- =========================
CREATE TYPE integration_type AS ENUM (
    'REST_API',
    'SOAP',
    'SFTP',
    'DATABASE',
    'MANUAL'
);

-- =========================
-- ENUM: content_type
-- =========================
CREATE TYPE content_type AS ENUM (
    'APPLICATION_JSON',
    'APPLICATION_XML',
    'MULTIPART_FORM_DATA',
    'FORM_URLENCODED'
);

-- =========================
-- ENUM: connection_status
-- =========================
CREATE TYPE connection_status AS ENUM (
    'ACTIVE',
    'DEGRADED',
    'UNREACHABLE',
    'SIMULATED'
);

-- =========================
-- ENUM: simulation_mode
-- =========================
CREATE TYPE simulation_mode AS ENUM (
    'AUTO_APPROVE',
    'AUTO_REJECT',
    'MANUAL'
);

-- =========================
-- ENUM: request_status
-- =========================
CREATE TYPE request_status AS ENUM (
    'SUBMITTED',
    'VALIDATED',
    'FORWARDED',
    'UNDER_REVIEW',
    'APPROVED',
    'REJECTED',
    'COMPLETED',
    'CANCELLED',
    'FAILED'
);

CREATE TYPE api_key_environment AS ENUM ('TEST', 'LIVE');

CREATE TYPE api_key_status AS ENUM (
    'ACTIVE',
    'REVOKED',
    'EXPIRED'
);