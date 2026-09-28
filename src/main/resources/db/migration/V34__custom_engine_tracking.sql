-- V34__custom_engine_tracking.sql
-- Tracks which engine a citizen application's workflow runs on and, when the
-- custom (Camunda-free) engine is used, the custom instance key.
-- EngineType values: 'CAMUNDA' (default) or 'CUSTOM'.
-- Reversible: ALTER TABLE ... DROP COLUMN + delete the flyway history row.

ALTER TABLE public.citizen_applications
    ADD COLUMN engine_type        VARCHAR(20) NULL,
    ADD COLUMN custom_instance_key VARCHAR(64) NULL;
