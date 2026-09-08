-- V27__create_public_organization.sql
-- An Organization (agency/bureau) sits under a broad Sector and is the
-- operative unit that runs services. Hierarchy: Sector -> Organization -> Category -> Service -> Type -> Document.
-- (Category still references Sector directly; Organization is an additional
--  classification added additively on top of the existing catalog.)

-- ============================================================
-- ORGANIZATION
-- ============================================================
CREATE TABLE public.public_organization (
    id             UUID            NOT NULL,
    sector_id      UUID            NOT NULL,
    code           VARCHAR(50)     NOT NULL,
    name           VARCHAR(255)    NOT NULL,
    description    TEXT,
    is_active      BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_public_organization PRIMARY KEY (id),
    CONSTRAINT uq_public_organization_code UNIQUE (code),
    CONSTRAINT fk_organization_sector
        FOREIGN KEY (sector_id) REFERENCES public.public_sector (id)
);

CREATE INDEX idx_organization_sector ON public.public_organization (sector_id);
