-- V37__dynamic_form_catalog_types.sql
-- Aligns passport service types to canonical uppercase codes and adds the
-- missing passport types, then seeds the Driving License and Tax catalog
-- branches (categories, organizations, services, types, documents) plus
-- workflow bindings so catalog-driven citizen applications route correctly.

-- ============================================================
-- 1. PASSPORT — canonical type codes + missing types
-- ============================================================
DELETE FROM public.public_service_type
WHERE service_id = 'bbbbbbb1-0000-0000-0000-000000000001'
  AND type_code = 'new_pass';

UPDATE public.public_service_type
SET type_code = 'NEW', display_name = 'New Passport'
WHERE service_id = 'bbbbbbb1-0000-0000-0000-000000000001'
  AND type_code = 'new';

UPDATE public.public_service_type
SET type_code = 'RENEWAL', display_name = 'Passport Renewal'
WHERE service_id = 'bbbbbbb1-0000-0000-0000-000000000001'
  AND type_code = 'renewal';

UPDATE public.public_service_type
SET type_code = 'LOST', display_name = 'Lost Passport Replacement'
WHERE service_id = 'bbbbbbb1-0000-0000-0000-000000000001'
  AND type_code = 'lost';

INSERT INTO public.public_service_type (id, service_id, type_code, display_name, cost, processing_days, is_active)
VALUES
    ('ccccccc1-0000-0000-0000-000000000004', 'bbbbbbb1-0000-0000-0000-000000000001', 'DAMAGED',    'Damaged Passport Replacement', 3500.00, 21, TRUE),
    ('ccccccc1-0000-0000-0000-000000000005', 'bbbbbbb1-0000-0000-0000-000000000001', 'EMERGENCY',  'Emergency Passport',           5000.00, 2,  TRUE),
    ('ccccccc1-0000-0000-0000-000000000006', 'bbbbbbb1-0000-0000-0000-000000000001', 'DIPLOMATIC', 'Diplomatic Passport',          4000.00, 7,  TRUE)
ON CONFLICT (service_id, type_code) DO NOTHING;

-- Per-type required documents for the new passport types.
INSERT INTO public.public_service_document (id, service_type_id, document_name, document_code, is_mandatory, max_count)
VALUES
    ('ddddddd1-0000-0000-0000-000000000003', 'ccccccc1-0000-0000-0000-000000000004', 'Damaged Passport (Original)', 'DAMAGED_PASSPORT', TRUE, 1),
    ('ddddddd1-0000-0000-0000-000000000004', 'ccccccc1-0000-0000-0000-000000000005', 'Police / Urgency Document',   'POLICE_REPORT',    TRUE, 1),
    ('ddddddd1-0000-0000-0000-000000000005', 'ccccccc1-0000-0000-0000-000000000006', 'Diplomatic Note Verbale',    'NOTE_VERBALE',     TRUE, 1)
ON CONFLICT (id) DO NOTHING;

-- Keep the type-reference picker in sync (add DAMAGED under Immigration).
INSERT INTO public.service_type_reference (id, service_category, service_type, label, sort_order)
VALUES (gen_random_uuid(), 'Immigration', 'DAMAGED', 'Damaged Passport', 35)
ON CONFLICT (service_category, service_type) DO NOTHING;

-- ============================================================
-- 2. DRIVING LICENSE catalog branch
-- ============================================================
INSERT INTO public.public_organization (id, code, name, description, is_active)
VALUES
    ('f0f0f0f1-0000-0000-0000-000000000001', 'TRANSPORT_AUTHORITY', 'Transport & Driving Authority', 'Driving licensing and road transport services', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.public_service_category (id, code, name, description, is_active)
VALUES
    ('aaaaaaa1-0000-0000-0000-000000000008', 'DRIVING_LICENSE', 'Driving License', 'Driving licenses and permits', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.public_service (id, category_id, org_id, code, name, description, status, bpmn_process_id, default_cost, default_processing_days, requires_documents, is_online)
VALUES
    ('bbbbbbb1-0000-0000-0000-000000000004', 'aaaaaaa1-0000-0000-0000-000000000008', 'f0f0f0f1-0000-0000-0000-000000000001',
     'DRIVERS_LICENSE', 'Drivers License', 'Driving license issuance, renewal and permits',
     'ACTIVE', 'process-drivers-license', 500.00, 10, TRUE, TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.public_service_type (id, service_id, type_code, display_name, cost, processing_days, is_active)
VALUES
    ('ccccccc1-0000-0000-0000-000000000010', 'bbbbbbb1-0000-0000-0000-000000000004', 'NEW',            'New Driving License',         500.00, 10, TRUE),
    ('ccccccc1-0000-0000-0000-000000000011', 'bbbbbbb1-0000-0000-0000-000000000004', 'RENEWAL',        'Driving License Renewal',     300.00, 5,  TRUE),
    ('ccccccc1-0000-0000-0000-000000000012', 'bbbbbbb1-0000-0000-0000-000000000004', 'REPLACEMENT',    'Lost or Damaged Replacement', 250.00, 5,  TRUE),
    ('ccccccc1-0000-0000-0000-000000000013', 'bbbbbbb1-0000-0000-0000-000000000004', 'INTERNATIONAL',  'International Driving Permit', 800.00, 7,  TRUE)
ON CONFLICT (service_id, type_code) DO NOTHING;

INSERT INTO public.public_service_document (id, service_type_id, document_name, document_code, is_mandatory, max_count)
VALUES
    ('ddddddd1-0000-0000-0000-000000000006', 'ccccccc1-0000-0000-0000-000000000010', 'Medical Fitness Report',       'MEDICAL_REPORT', TRUE, 1),
    ('ddddddd1-0000-0000-0000-000000000007', 'ccccccc1-0000-0000-0000-000000000011', 'Previous Driving License',     'OLD_LICENSE',    TRUE, 1),
    ('ddddddd1-0000-0000-0000-000000000008', 'ccccccc1-0000-0000-0000-000000000012', 'Police Report (Loss)',         'POLICE_REPORT',  TRUE, 1)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.service_type_reference (id, service_category, service_type, label, sort_order)
VALUES
    (gen_random_uuid(), 'Drivers License', 'NEW',           'New Driving License',          10),
    (gen_random_uuid(), 'Drivers License', 'RENEWAL',       'Driving License Renewal',      20),
    (gen_random_uuid(), 'Drivers License', 'REPLACEMENT',   'Lost or Damaged Replacement',  30),
    (gen_random_uuid(), 'Drivers License', 'INTERNATIONAL', 'International Driving Permit', 40)
ON CONFLICT (service_category, service_type) DO NOTHING;

-- ============================================================
-- 3. TAX catalog branch
-- ============================================================
-- The MOR organization is seeded here rather than assumed. It was only ever
-- present on long-lived development databases (added by hand), so on a database
-- replayed from empty the TAX_COLLECTION insert below failed its foreign key
-- against public_organization.
INSERT INTO public.public_organization (id, code, name, description, is_active)
VALUES
    ('ac06f126-6578-41af-93f6-42069090e27f', 'MOR', 'Ministry of Revenues', 'Ministry of Revenues', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.public_service_category (id, code, name, description, is_active)
VALUES
    ('aaaaaaa1-0000-0000-0000-000000000009', 'TAX', 'Tax', 'Tax filing, assessment and clearance', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.public_service (id, category_id, org_id, code, name, description, status, bpmn_process_id, default_cost, default_processing_days, requires_documents, is_online)
VALUES
    ('bbbbbbb1-0000-0000-0000-000000000005', 'aaaaaaa1-0000-0000-0000-000000000009', 'ac06f126-6578-41af-93f6-42069090e27f',
     'TAX_COLLECTION', 'Tax Collection', 'Tax filing, assessment, clearance and exemption',
     'ACTIVE', 'process-tax-collection', 0.00, 5, TRUE, TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.public_service_type (id, service_id, type_code, display_name, cost, processing_days, is_active)
VALUES
    ('ccccccc1-0000-0000-0000-000000000020', 'bbbbbbb1-0000-0000-0000-000000000005', 'TAX_FILING',         'Tax Filing',                  0.00, 5, TRUE),
    ('ccccccc1-0000-0000-0000-000000000021', 'bbbbbbb1-0000-0000-0000-000000000005', 'TAX_AMENDMENT',      'Amended Return',              0.00, 7, TRUE),
    ('ccccccc1-0000-0000-0000-000000000022', 'bbbbbbb1-0000-0000-0000-000000000005', 'TAX_CERTIFICATION',  'Tax Clearance Certificate',   200.00, 3, TRUE),
    ('ccccccc1-0000-0000-0000-000000000023', 'bbbbbbb1-0000-0000-0000-000000000005', 'TAX_EXEMPTION',      'Tax Exemption',               0.00, 10, TRUE)
ON CONFLICT (service_id, type_code) DO NOTHING;

INSERT INTO public.service_type_reference (id, service_category, service_type, label, sort_order)
VALUES
    (gen_random_uuid(), 'Tax Collection', 'TAX_FILING',        'Tax Filing',                 10),
    (gen_random_uuid(), 'Tax Collection', 'TAX_AMENDMENT',     'Amended Return',             20),
    (gen_random_uuid(), 'Tax Collection', 'TAX_CERTIFICATION', 'Tax Clearance Certificate',  30),
    (gen_random_uuid(), 'Tax Collection', 'TAX_EXEMPTION',     'Tax Exemption',              40)
ON CONFLICT (service_category, service_type) DO NOTHING;

-- ============================================================
-- 4. Workflow bindings for the catalog services (serviceId-keyed routing)
--    The PASSPORT_APP catalog service is bound to the existing passport
--    process so catalog-driven applications route like the legacy binding.
-- ============================================================
INSERT INTO public.service_workflow_binding (id, service_id, service_name, service_category, bpmn_process_id, active, lifecycle_status)
VALUES
    ('f1f1f1f1-0000-0000-0000-000000000001', 'bbbbbbb1-0000-0000-0000-000000000001', 'Passport Application', 'Passport', 'process-passport-application', TRUE, 'ACTIVE'),
    ('f1f1f1f1-0000-0000-0000-000000000002', 'bbbbbbb1-0000-0000-0000-000000000004', 'Drivers License',     'Drivers License', 'process-drivers-license', TRUE, 'ACTIVE'),
    ('f1f1f1f1-0000-0000-0000-000000000003', 'bbbbbbb1-0000-0000-0000-000000000005', 'Tax Collection',      'Tax Collection', 'process-tax-collection', TRUE, 'ACTIVE')
ON CONFLICT (service_id) DO NOTHING;