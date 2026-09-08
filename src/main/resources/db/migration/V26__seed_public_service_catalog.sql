-- V26__seed_public_service_catalog.sql
-- Seed starter sectors -> categories -> services -> types for the catalog.
-- Idempotent via ON CONFLICT DO NOTHING. Deterministic UUIDs so references are stable.

-- ---- SECTORS ----------------------------------------------------------------
INSERT INTO public.public_sector (id, code, name, description, is_active)
VALUES
    ('11111111-1111-1111-1111-111111111111', 'IMMIGRATION', 'Immigration & Citizenship', 'Passport, visa and citizenship services', TRUE),
    ('22222222-2222-2222-2222-222222222222', 'TRADE', 'Trade & Industry', 'Business licensing and trade services', TRUE),
    ('33333333-3333-3333-3333-333333333333', 'HEALTH', 'Health', 'Health certification and licensing services', TRUE),
    ('44444444-4444-4444-4444-444444444444', 'EDUCATION', 'Education', 'Education and teaching services', TRUE)
ON CONFLICT (code) DO NOTHING;

-- ---- CATEGORIES -------------------------------------------------------------
-- Immigration
INSERT INTO public.public_service_category (id, sector_id, code, name, description, is_active)
VALUES
    ('aaaaaaa1-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', 'PASSPORT', 'Passport', 'Passport issuance and renewal', TRUE),
    ('aaaaaaa1-0000-0000-0000-000000000002', '11111111-1111-1111-1111-111111111111', 'VISA', 'Visa', 'Entry and residence visas', TRUE),
    ('aaaaaaa1-0000-0000-0000-000000000003', '11111111-1111-1111-1111-111111111111', 'BIRTH_CERTIFICATE', 'Birth Certificate', 'Birth certificate registration', TRUE)
ON CONFLICT (code) DO NOTHING;

-- Trade
INSERT INTO public.public_service_category (id, sector_id, code, name, description, is_active)
VALUES
    ('aaaaaaa1-0000-0000-0000-000000000004', '22222222-2222-2222-2222-222222222222', 'BUSINESS_LICENSE', 'Business License', 'Business and trade licensing', TRUE),
    ('aaaaaaa1-0000-0000-0000-000000000005', '22222222-2222-2222-2222-222222222222', 'CONSTRUCTION', 'Construction', 'Construction and building permits', TRUE)
ON CONFLICT (code) DO NOTHING;

-- Health
INSERT INTO public.public_service_category (id, sector_id, code, name, description, is_active)
VALUES
    ('aaaaaaa1-0000-0000-0000-000000000006', '33333333-3333-3333-3333-333333333333', 'HEALTH_CERTIFICATE', 'Health Certificate', 'Health and food-handling certificates', TRUE)
ON CONFLICT (code) DO NOTHING;

-- Education
INSERT INTO public.public_service_category (id, sector_id, code, name, description, is_active)
VALUES
    ('aaaaaaa1-0000-0000-0000-000000000007', '44444444-4444-4444-4444-444444444444', 'TEACHER_LICENSE', 'Teacher License', 'Teacher licensing and accreditation', TRUE)
ON CONFLICT (code) DO NOTHING;

-- ---- SERVICES ---------------------------------------------------------------
-- Passport
INSERT INTO public.public_service (id, category_id, code, name, description, status, bpmn_process_id, default_cost, default_processing_days, requires_documents, is_online)
VALUES
    ('bbbbbbb1-0000-0000-0000-000000000001', 'aaaaaaa1-0000-0000-0000-000000000001', 'PASSPORT_APP', 'Passport Application', 'Ordinary passport application', 'ACTIVE', 'process-passport-application', 3000.00, 14, TRUE, TRUE)
ON CONFLICT (code) DO NOTHING;

-- Trade License
INSERT INTO public.public_service (id, category_id, code, name, description, status, bpmn_process_id, default_cost, default_processing_days, requires_documents, is_online)
VALUES
    ('bbbbbbb1-0000-0000-0000-000000000002', 'aaaaaaa1-0000-0000-0000-000000000004', 'TRADE_LICENSE', 'Trade License', 'General trade license', 'ACTIVE', 'process-trade-license', 5000.00, 30, TRUE, TRUE)
ON CONFLICT (code) DO NOTHING;

-- Construction Permit
INSERT INTO public.public_service (id, category_id, code, name, description, status, bpmn_process_id, default_cost, default_processing_days, requires_documents, is_online)
VALUES
    ('bbbbbbb1-0000-0000-0000-000000000003', 'aaaaaaa1-0000-0000-0000-000000000005', 'CONSTRUCTION_PERMIT', 'Construction Permit', 'Building construction permit', 'ACTIVE', 'process-construction-permit', 10000.00, 45, TRUE, TRUE)
ON CONFLICT (code) DO NOTHING;

-- ---- TYPES ------------------------------------------------------------------
INSERT INTO public.public_service_type (id, service_id, type_code, display_name, cost, processing_days, is_active)
VALUES
    ('ccccccc1-0000-0000-0000-000000000001', 'bbbbbbb1-0000-0000-0000-000000000001', 'new', 'New Passport', 3000.00, 14, TRUE),
    ('ccccccc1-0000-0000-0000-000000000002', 'bbbbbbb1-0000-0000-0000-000000000001', 'renewal', 'Passport Renewal', 2500.00, 14, TRUE),
    ('ccccccc1-0000-0000-0000-000000000003', 'bbbbbbb1-0000-0000-0000-000000000001', 'lost', 'Lost Passport Replacement', 3500.00, 21, TRUE)
ON CONFLICT (service_id, type_code) DO NOTHING;

-- ---- DOCUMENTS (Passport new type) ------------------------------------------
INSERT INTO public.public_service_document (id, service_type_id, document_name, document_code, is_mandatory, max_count)
VALUES
    ('ddddddd1-0000-0000-0000-000000000001', 'ccccccc1-0000-0000-0000-000000000001', 'Passport Photo', 'PASSPORT_PHOTO', TRUE, 1),
    ('ddddddd1-0000-0000-0000-000000000002', 'ccccccc1-0000-0000-0000-000000000001', 'National ID Copy', 'NATIONAL_ID', TRUE, 1)
ON CONFLICT (id) DO NOTHING;
