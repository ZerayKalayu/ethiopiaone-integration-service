-- V106__add_trade_license_service_types.sql
-- Trade License service (bbbbbbb1-0000-0000-0000-000000000002) has public_service_type
-- rows only in lowercase ('nbr', 'renew_bl'), but form_definition.service_type must be
-- UPPERCASE (chk_form_definition_type_upper) and the case-sensitive FK from
-- form_definition.service_type -> public_service_type.type_code rejects the uppercase
-- value that form_definition stores. Seed uppercase variants so typed Trade License
-- forms can be authored in the modeler:
--   "Unknown or invalid serviceId/serviceType: the service type must match an
--    existing public_service_type row for that service (service_type is case-sensitive)."

INSERT INTO public.public_service_type (id, service_id, type_code, display_name, cost, processing_days, is_active)
VALUES
    (gen_random_uuid(), 'bbbbbbb1-0000-0000-0000-000000000002', 'NBR',       'New Business Registration', 5000.00, 30, TRUE),
    (gen_random_uuid(), 'bbbbbbb1-0000-0000-0000-000000000002', 'RENEW_BL',  'Renewal of Business License', 4000.00, 15, TRUE)
ON CONFLICT (service_id, type_code) DO NOTHING;

INSERT INTO public.service_type_reference (id, service_category, service_type, label, sort_order) VALUES
    (gen_random_uuid(), 'Trade & Industry', 'NBR',       'New Business Registration', 10),
    (gen_random_uuid(), 'Trade & Industry', 'RENEW_BL',  'Renewal of Business License', 20)
ON CONFLICT (service_category, service_type) DO NOTHING;
