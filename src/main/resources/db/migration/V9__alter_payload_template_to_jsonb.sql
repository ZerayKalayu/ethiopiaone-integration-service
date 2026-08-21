ALTER TABLE service_integrations
ALTER COLUMN payload_template TYPE jsonb
USING payload_template::jsonb;