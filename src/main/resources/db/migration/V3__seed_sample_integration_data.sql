-- =============================================================================
-- V3__seed_sample_integration_data.sql
-- EthiopiaOne Integration Service — Sample Seed Data
--
-- Seeds 6 realistic Ethiopian government agency integrations
-- and 3 sample citizen profiles for MVP/dev testing.
--
-- All integrations use SIMULATED connection_status for MVP.
-- service_id values are placeholder UUIDs —
-- replace with real IDs from service-catalog after seeding.
-- =============================================================================


-- =============================================================================
-- SECTION 1: SERVICE INTEGRATIONS
-- Simulates the following Ethiopian government agencies:
--   1. Ministry of Finance (MOF)              → REST_API / AUTO_APPROVE
--   2. Civil Registration Agency (CIVIL_REG)  → SOAP    / MANUAL
--   3. Immigration & Citizenship (IMMIGRATION)→ REST_API / AUTO_APPROVE
--   4. Ethiopian Revenue & Customs (ERCA)     → REST_API / AUTO_APPROVE
--   5. Land Administration Authority (LAA)    → DATABASE / MANUAL
--   6. Business Registration Office (BRO)     → MANUAL   / AUTO_REJECT
-- =============================================================================

INSERT INTO service_integrations (
    id,
    service_id,
    agency_name,
    agency_code,
    enabled,
    integration_type,
    base_url,
    api_version,
    timeout_seconds,
    content_type,
    description,
    connection_status,
    idempotency_enabled,
    circuit_breaker_enabled,
    rate_limit,
    cache_ttl_seconds,
    simulation_mode,
    created_at,
    updated_at
)
VALUES

-- 1. Ministry of Finance ──────────────────────────────────────────────────────
(
    'a1b2c3d4-0001-0001-0001-000000000001',
    'f0000001-0000-0000-0000-000000000001',   -- placeholder service-catalog ID
    'Ministry of Finance',
    'MOF',
    TRUE,
    'REST_API',
    'https://api.mof.gov.et',
    'v1',
    30,
    'APPLICATION_JSON',
    'Ministry of Finance integration for tax clearance and financial service requests.',
    'SIMULATED',
    TRUE,
    TRUE,
    200,
    300,
    'AUTO_APPROVE',
    NOW(),
    NOW()
),

-- 2. Civil Registration Agency ────────────────────────────────────────────────
(
    'a1b2c3d4-0002-0002-0002-000000000002',
    'f0000002-0000-0000-0000-000000000002',
    'Civil Registration Agency',
    'CIVIL_REG',
    TRUE,
    'SOAP',
    'https://soap.civilreg.gov.et',
    'v2',
    60,
    'APPLICATION_XML',
    'Civil Registration Agency for birth certificates, marriage, '
        || 'and civil applicationStatus documentation.',
    'SIMULATED',
    TRUE,
    TRUE,
    100,
    600,
    'MANUAL',
    NOW(),
    NOW()
),

-- 3. Immigration & Citizenship Service ───────────────────────────────────────
(
    'a1b2c3d4-0003-0003-0003-000000000003',
    'f0000003-0000-0000-0000-000000000003',
    'Immigration & Citizenship Service',
    'IMMIGRATION',
    TRUE,
    'REST_API',
    'https://api.immigration.gov.et',
    'v1',
    45,
    'APPLICATION_JSON',
    'Immigration and Citizenship Service for passport issuance, '
        || 'visa processing, and citizenship applications.',
    'SIMULATED',
    TRUE,
    TRUE,
    150,
    300,
    'AUTO_APPROVE',
    NOW(),
    NOW()
),

-- 4. Ethiopian Revenue & Customs Authority ───────────────────────────────────
(
    'a1b2c3d4-0004-0004-0004-000000000004',
    'f0000004-0000-0000-0000-000000000004',
    'Ethiopian Revenue & Customs Authority',
    'ERCA',
    TRUE,
    'REST_API',
    'https://api.erca.gov.et',
    'v2',
    30,
    'APPLICATION_JSON',
    'ERCA integration for TIN registration, tax clearance certificates, '
        || 'and customs declarations.',
    'SIMULATED',
    TRUE,
    TRUE,
    300,
    180,
    'AUTO_APPROVE',
    NOW(),
    NOW()
),

-- 5. Land Administration Authority ───────────────────────────────────────────
(
    'a1b2c3d4-0005-0005-0005-000000000005',
    'f0000005-0000-0000-0000-000000000005',
    'Land Administration Authority',
    'LAA',
    TRUE,
    'DATABASE',
    'https://db.landadmin.gov.et',
    'v1',
    90,
    'APPLICATION_JSON',
    'Land Administration Authority for land registration, title deeds, '
        || 'and property transfer services.',
    'SIMULATED',
    FALSE,
    TRUE,
    50,
    900,
    'MANUAL',
    NOW(),
    NOW()
),

-- 6. Business Registration Office ────────────────────────────────────────────
(
    'a1b2c3d4-0006-0006-0006-000000000006',
    'f0000006-0000-0000-0000-000000000006',
    'Business Registration Office',
    'BRO',
    TRUE,
    'MANUAL',
    'https://portal.businessreg.gov.et',
    'v1',
    120,
    'MULTIPART_FORM_DATA',
    'Business Registration Office for trade name registration, '
        || 'commercial licenses, and business renewals. '
        || 'Currently set to AUTO_REJECT to test rejection flow in MVP.',
    'SIMULATED',
    TRUE,
    FALSE,
    75,
    300,
    'AUTO_REJECT',
    NOW(),
    NOW()
);

-- =============================================================================
-- SECTION 2: CITIZEN PROFILES
-- Three sample citizen profiles covering:
--   - A citizen in Addis Ababa (most common case)
--   - A citizen in Dire Dawa (second city)
--   - A civil servant (agency officer persona)
-- =============================================================================

INSERT INTO citizen_profiles (
    id,
    keycloak_user_id,
    full_name,
    national_id,
    phone_number,
    email,
    region,
    city,
    subcity,
    date_of_birth,
    created_at,
    updated_at
)
VALUES

-- Citizen 1: Addis Ababa resident ─────────────────────────────────────────────
(
    'b1c2d3e4-0001-0001-0001-000000000001',
    'citizen-keycloak-sub-0001',
    'Abebe Girma',
    'ETH-NAT-10000001',
    '+251911000001',
    'abebe.girma@email.com',
    'Addis Ababa',
    'Addis Ababa',
    'Bole',
    '1990-05-15',
    NOW(),
    NOW()
),

-- Citizen 2: Dire Dawa resident ───────────────────────────────────────────────
(
    'b1c2d3e4-0002-0002-0002-000000000002',
    'citizen-keycloak-sub-0002',
    'Tigist Bekele',
    'ETH-NAT-10000002',
    '+251922000002',
    'tigist.bekele@email.com',
    'Dire Dawa',
    'Dire Dawa',
    'Sabian',
    '1985-11-22',
    NOW(),
    NOW()
),

-- Citizen 3: Civil servant / agency officer ───────────────────────────────────
(
    'b1c2d3e4-0003-0003-0003-000000000003',
    'officer-keycloak-sub-0003',
    'Dawit Haile',
    'ETH-NAT-10000003',
    '+251933000003',
    'dawit.haile@mof.gov.et',
    'Addis Ababa',
    'Addis Ababa',
    'Kirkos',
    '1982-03-08',
    NOW(),
    NOW()
);

-- =============================================================================
-- SECTION 3: SAMPLE SERVICE REQUESTS
-- Three requests covering the three simulation paths:
--   1. AUTO_APPROVE path  → MOF tax clearance     → ends APPROVED
--   2. MANUAL path        → Civil Reg birth cert  → stays UNDER_REVIEW
--   3. AUTO_REJECT path   → BRO trade name        → ends REJECTED
-- =============================================================================

INSERT INTO service_requests (
    id,
    citizen_profile_id,
    service_id,
    service_integration_id,
    reference_number,
    status,
    submission_payload,
    agency_response,
    rejection_reason,
    submitted_at,
    resolved_at,
    estimated_completion_date
)
VALUES

-- Request 1: AUTO_APPROVE — Tax Clearance (MOF) ───────────────────────────────
(
    'c1d2e3f4-0001-0001-0001-000000000001',
    'b1c2d3e4-0001-0001-0001-000000000001',
    'f0000001-0000-0000-0000-000000000001',
    'a1b2c3d4-0001-0001-0001-000000000001',
    'ETH-2025-00001',
    'APPROVED',
    '{
        "applicantName": "Abebe Girma",
        "nationalId": "ETH-NAT-10000001",
        "taxYear": "2024",
        "requestType": "TAX_CLEARANCE",
        "businessType": "INDIVIDUAL"
    }',
    '{
        "agencyCode": "MOF",
        "agencyName": "Ministry of Finance",
        "decision": "APPROVED",
        "externalRef": "MOF-SIM-A1B2C3",
        "processedAt": "2025-01-15T09:30:00",
        "referenceNote": "Auto-approved by simulation"
    }',
    NULL,
    NOW() - INTERVAL '5 days',
    NOW() - INTERVAL '5 days',
    NOW() + INTERVAL '3 days'
),

-- Request 2: MANUAL — Birth Certificate (CIVIL_REG) ──────────────────────────
(
    'c1d2e3f4-0002-0002-0002-000000000002',
    'b1c2d3e4-0002-0002-0002-000000000002',
    'f0000002-0000-0000-0000-000000000002',
    'a1b2c3d4-0002-0002-0002-000000000002',
    'ETH-2025-00002',
    'UNDER_REVIEW',
    '{
        "applicantName": "Tigist Bekele",
        "nationalId": "ETH-NAT-10000002",
        "requestType": "BIRTH_CERTIFICATE",
        "childName": "Meron Bekele",
        "dateOfBirth": "2024-08-10",
        "placeOfBirth": "Dire Dawa General Hospital",
        "fatherName": "Bekele Tadesse",
        "motherName": "Tigist Bekele"
    }',
    NULL,
    NULL,
    NOW() - INTERVAL '2 days',
    NULL,
    NOW() + INTERVAL '7 days'
),

-- Request 3: AUTO_REJECT — Trade Name (BRO) ───────────────────────────────────
(
    'c1d2e3f4-0003-0003-0003-000000000003',
    'b1c2d3e4-0001-0001-0001-000000000001',
    'f0000006-0000-0000-0000-000000000006',
    'a1b2c3d4-0006-0006-0006-000000000006',
    'ETH-2025-00003',
    'REJECTED',
    '{
        "applicantName": "Abebe Girma",
        "nationalId": "ETH-NAT-10000001",
        "requestType": "TRADE_NAME_REGISTRATION",
        "proposedName": "Abebe General Trading",
        "businessType": "SOLE_PROPRIETORSHIP",
        "region": "Addis Ababa"
    }',
    NULL,
    'Rejected by simulation policy for agency: BRO',
    NOW() - INTERVAL '1 day',
    NOW() - INTERVAL '1 day',
    NULL
);

-- =============================================================================
-- SECTION 4: REQUEST STATUS HISTORY
-- Audit trail entries for all three sample requests above.
-- =============================================================================

INSERT INTO request_status_history (
    id,
    service_request_id,
    from_status,
    to_status,
    changed_by,
    note,
    changed_at
)
VALUES

-- ── Request 1 history (AUTO_APPROVE path) ────────────────────────────────────
(
    'd1e2f3a4-1001-1001-1001-000000000001',
    'c1d2e3f4-0001-0001-0001-000000000001',
    NULL,
    'SUBMITTED',
    'citizen-keycloak-sub-0001',
    'Request submitted by citizen',
    NOW() - INTERVAL '5 days'
),
(
    'd1e2f3a4-1001-1001-1001-000000000002',
    'c1d2e3f4-0001-0001-0001-000000000001',
    'SUBMITTED',
    'FORWARDED',
    'SYSTEM',
    'Forwarded to agency: MOF',
    NOW() - INTERVAL '5 days' + INTERVAL '5 seconds'
),
(
    'd1e2f3a4-1001-1001-1001-000000000003',
    'c1d2e3f4-0001-0001-0001-000000000001',
    'FORWARDED',
    'APPROVED',
    'SYSTEM',
    'Agency auto-approved: MOF-SIM-A1B2C3',
    NOW() - INTERVAL '5 days' + INTERVAL '10 seconds'
),

-- ── Request 2 history (MANUAL path) ──────────────────────────────────────────
(
    'd1e2f3a4-2002-2002-2002-000000000001',
    'c1d2e3f4-0002-0002-0002-000000000002',
    NULL,
    'SUBMITTED',
    'citizen-keycloak-sub-0002',
    'Request submitted by citizen',
    NOW() - INTERVAL '2 days'
),
(
    'd1e2f3a4-2002-2002-2002-000000000002',
    'c1d2e3f4-0002-0002-0002-000000000002',
    'SUBMITTED',
    'FORWARDED',
    'SYSTEM',
    'Forwarded to agency: CIVIL_REG',
    NOW() - INTERVAL '2 days' + INTERVAL '5 seconds'
),
(
    'd1e2f3a4-2002-2002-2002-000000000003',
    'c1d2e3f4-0002-0002-0002-000000000002',
    'FORWARDED',
    'UNDER_REVIEW',
    'SYSTEM',
    'Pending manual review by agency officer',
    NOW() - INTERVAL '2 days' + INTERVAL '10 seconds'
),

-- ── Request 3 history (AUTO_REJECT path) ─────────────────────────────────────
(
    'd1e2f3a4-3003-3003-3003-000000000001',
    'c1d2e3f4-0003-0003-0003-000000000003',
    NULL,
    'SUBMITTED',
    'citizen-keycloak-sub-0001',
    'Request submitted by citizen',
    NOW() - INTERVAL '1 day'
),
(
    'd1e2f3a4-3003-3003-3003-000000000002',
    'c1d2e3f4-0003-0003-0003-000000000003',
    'SUBMITTED',
    'FORWARDED',
    'SYSTEM',
    'Forwarded to agency: BRO',
    NOW() - INTERVAL '1 day' + INTERVAL '5 seconds'
),
(
    'd1e2f3a4-3003-3003-3003-000000000003',
    'c1d2e3f4-0003-0003-0003-000000000003',
    'FORWARDED',
    'REJECTED',
    'SYSTEM',
    'Rejected by simulation policy for agency: BRO',
    NOW() - INTERVAL '1 day' + INTERVAL '10 seconds'
);