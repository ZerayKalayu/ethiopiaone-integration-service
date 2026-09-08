-- V32: Remove Public Sector concept.
-- Reverses the earlier "sector" hierarchy. Organizations and Service Categories
-- become free-standing (no sector dependency). The public_sector table and its
-- foreign keys / columns are dropped entirely.

-- Drop the foreign-key constraints pointing at public_sector.
ALTER TABLE public_organization          DROP CONSTRAINT IF EXISTS fk_organization_sector;
ALTER TABLE public_service_category      DROP CONSTRAINT IF EXISTS fk_category_sector;

-- Drop the lookup indexes on the sector_id columns.
DROP INDEX IF EXISTS idx_organization_sector;
DROP INDEX IF EXISTS idx_category_sector;

-- Drop the sector_id columns now that the FKs and indexes are gone.
ALTER TABLE public_organization          DROP COLUMN IF EXISTS sector_id;
ALTER TABLE public_service_category      DROP COLUMN IF EXISTS sector_id;

-- Drop the public_sector table itself.
DROP TABLE IF EXISTS public_sector;