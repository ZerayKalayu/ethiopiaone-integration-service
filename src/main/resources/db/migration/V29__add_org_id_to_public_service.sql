-- V29__add_org_id_to_public_service.sql
-- Adds org_id FK to public_service so each service explicitly records
-- which Public Organization delivers it (REQUIRED for active services).

-- 1. Add column nullable (for safe backfill)
ALTER TABLE public_service ADD COLUMN org_id UUID;

-- 2. Backfill existing services: pick the first org (by code) in the same sector
UPDATE public_service s
SET org_id = (
    SELECT o.id FROM public_organization o
    JOIN public_service_category c ON o.sector_id = c.sector_id
    WHERE s.category_id = c.id
    ORDER BY o.code
    LIMIT 1
);

-- 3. Now enforce NOT NULL
ALTER TABLE public_service ALTER COLUMN org_id SET NOT NULL;

-- 4. Add FK constraint
ALTER TABLE public_service ADD CONSTRAINT fk_service_org
    FOREIGN KEY (org_id) REFERENCES public_organization (id);

-- 5. Index for org-based lookups
CREATE INDEX idx_service_org ON public_service (org_id);
