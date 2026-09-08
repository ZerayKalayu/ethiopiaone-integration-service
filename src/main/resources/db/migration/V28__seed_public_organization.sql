-- V28__seed_public_organization.sql
-- Seed starter organizations under each seeded sector. Idempotent via ON CONFLICT.

-- Immigration sector (11111111-...)
INSERT INTO public.public_organization (id, sector_id, code, name, description, is_active)
VALUES
    ('eeeeeee1-0000-0000-0000-000000000001', '11111111-1111-1111-1111-111111111111', 'IMMIGRATION_AGENCY', 'Immigration & Citizenship Agency', 'Issues passports, visas and citizenship services', TRUE),
    ('eeeeeee1-0000-0000-0000-000000000002', '11111111-1111-1111-1111-111111111111', 'REFUGEE_REHABILITATION', 'Refugee & Returnee Rehabilitation', 'Refugee status and returnee support services', TRUE)
ON CONFLICT (code) DO NOTHING;

-- Trade sector (22222222-...)
INSERT INTO public.public_organization (id, sector_id, code, name, description, is_active)
VALUES
    ('eeeeeee1-0000-0000-0000-000000000003', '22222222-2222-2222-2222-222222222222', 'TRADE_BUREAU', 'Trade & Industry Bureau', 'Business licensing and trade facilitation', TRUE),
    ('eeeeeee1-0000-0000-0000-000000000004', '22222222-2222-2222-2222-222222222222', 'CONSTRUCTION_AUTHORITY', 'Construction Permit Authority', 'Building and construction permit issuance', TRUE)
ON CONFLICT (code) DO NOTHING;

-- Health sector (33333333-...)
INSERT INTO public.public_organization (id, sector_id, code, name, description, is_active)
VALUES
    ('eeeeeee1-0000-0000-0000-000000000005', '33333333-3333-3333-3333-333333333333', 'HEALTH_BUREAU', 'Health Bureau', 'Health certification and licensing', TRUE)
ON CONFLICT (code) DO NOTHING;

-- Education sector (44444444-...)
INSERT INTO public.public_organization (id, sector_id, code, name, description, is_active)
VALUES
    ('eeeeeee1-0000-0000-0000-000000000006', '44444444-4444-4444-4444-444444444444', 'EDUCATION_BUREAU', 'Education Bureau', 'Teacher licensing and accreditation', TRUE)
ON CONFLICT (code) DO NOTHING;
