-- V25__create_public_service_catalog.sql
-- Public service catalog: Sector → Category → Service → Type → Document.
-- Sits alongside existing citizen_applications and service_workflow_binding
-- (those are unchanged; wiring happens in a later migration).

-- ============================================================
-- 1. SECTOR — top-level domain grouping
-- ============================================================
CREATE TABLE public.public_sector (
    id             UUID            NOT NULL,
    code           VARCHAR(50)     NOT NULL,
    name           VARCHAR(255)    NOT NULL,
    description    TEXT,
    is_active      BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_public_sector PRIMARY KEY (id),
    CONSTRAINT uq_public_sector_code UNIQUE (code)
);

-- ============================================================
-- 2. CATEGORY — classification within a sector
-- ============================================================
CREATE TABLE public.public_service_category (
    id             UUID            NOT NULL,
    sector_id      UUID            NOT NULL,
    code           VARCHAR(50)     NOT NULL,
    name           VARCHAR(255)    NOT NULL,
    description    TEXT,
    is_active      BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_public_service_category PRIMARY KEY (id),
    CONSTRAINT uq_public_service_category_code UNIQUE (code),
    CONSTRAINT fk_category_sector
        FOREIGN KEY (sector_id) REFERENCES public.public_sector (id)
);

CREATE INDEX idx_category_sector ON public.public_service_category (sector_id);

-- ============================================================
-- 3. SERVICE — what citizens apply for
-- ============================================================
CREATE TABLE public.public_service (
    id                    UUID            NOT NULL,
    category_id           UUID            NOT NULL,
    code                  VARCHAR(100)    NOT NULL,
    name                  VARCHAR(255)    NOT NULL,
    description           TEXT,
    status                VARCHAR(20)     NOT NULL DEFAULT 'DRAFT',
    bpmn_process_id       VARCHAR(255),
    default_cost          DECIMAL(10,2),
    default_processing_days INT,
    requires_documents    BOOLEAN         NOT NULL DEFAULT FALSE,
    is_online             BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at            TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_public_service PRIMARY KEY (id),
    CONSTRAINT uq_public_service_code UNIQUE (code),
    CONSTRAINT fk_service_category
        FOREIGN KEY (category_id) REFERENCES public.public_service_category (id),
    CONSTRAINT chk_service_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE', 'RETIRED'))
);

CREATE INDEX idx_service_category ON public.public_service (category_id);
CREATE INDEX idx_service_status   ON public.public_service (status);
CREATE INDEX idx_service_bpmn     ON public.public_service (bpmn_process_id);

-- ============================================================
-- 4. TYPE — variant of a service (new, renewal, lost...)
-- ============================================================
CREATE TABLE public.public_service_type (
    id              UUID            NOT NULL,
    service_id      UUID            NOT NULL,
    type_code       VARCHAR(50)     NOT NULL,
    display_name    VARCHAR(255)    NOT NULL,
    cost            DECIMAL(10,2),
    processing_days INT,
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_public_service_type PRIMARY KEY (id),
    CONSTRAINT fk_type_service
        FOREIGN KEY (service_id) REFERENCES public.public_service (id),
    CONSTRAINT uq_service_type_code
        UNIQUE (service_id, type_code)
);

CREATE INDEX idx_type_service ON public.public_service_type (service_id);

-- ============================================================
-- 5. DOCUMENT — required docs per service type
-- ============================================================
CREATE TABLE public.public_service_document (
    id              UUID            NOT NULL,
    service_type_id UUID            NOT NULL,
    document_name   VARCHAR(255)    NOT NULL,
    document_code   VARCHAR(100)    NOT NULL,
    is_mandatory    BOOLEAN         NOT NULL DEFAULT TRUE,
    max_count       INT             NOT NULL DEFAULT 1,

    CONSTRAINT pk_public_service_document PRIMARY KEY (id),
    CONSTRAINT fk_doc_type
        FOREIGN KEY (service_type_id) REFERENCES public.public_service_type (id)
);

CREATE INDEX idx_doc_type ON public.public_service_document (service_type_id);
