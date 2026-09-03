-- ======================================================
-- ETHIOPIA ONE PLATFORM - DATABASE INITIALIZATION ONLY
-- ======================================================
-- NOTE: service_integration_db is created by Flyway migrations
-- inside eth1-integration-service. Do NOT add it here.

-- Core business services
CREATE DATABASE IF NOT EXISTS service_catalog_db;

-- Identity provider (Keycloak MUST have its own DB)
CREATE DATABASE IF NOT EXISTS keycloak;

-- Future services (recommended to prepare now)
CREATE DATABASE IF NOT EXISTS user_service_db;
CREATE DATABASE IF NOT EXISTS office_service_db;
CREATE DATABASE IF NOT EXISTS file_storage_db;
CREATE DATABASE IF NOT EXISTS notification_service_db;

-- Optional observability / analytics (recommended at scale)
CREATE DATABASE IF NOT EXISTS audit_service_db;
CREATE DATABASE IF NOT EXISTS metrics_db;
