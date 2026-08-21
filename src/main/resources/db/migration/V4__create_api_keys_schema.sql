-- V3__create_api_keys_table.sql

-- =========================
-- API KEYS TABLE
-- =========================
CREATE TABLE public.api_keys (

    -- =========================
    -- Identity
    -- =========================
                                 id                  UUID            NOT NULL,
                                 key_hash            VARCHAR(64)     NOT NULL,
                                 key_prefix          VARCHAR(30)     NOT NULL,
                                 name                VARCHAR(255)    NOT NULL,

    -- =========================
    -- Consumer Identity
    -- =========================
                                 consumer_service    VARCHAR(100)    NOT NULL,
                                 agency_code         VARCHAR(20)     NOT NULL DEFAULT 'ALL',

    -- =========================
    -- OAuth / Machine Identity
    -- =========================
                                 client_id           VARCHAR(255),
                                 client_secret       VARCHAR(500),

    -- =========================
    -- Environment & Status
    -- =========================
                                 environment         api_key_environment NOT NULL DEFAULT 'TEST',
                                 status              api_key_status  NOT NULL DEFAULT 'ACTIVE',
                                 enabled             BOOLEAN         NOT NULL DEFAULT TRUE,

    -- =========================
    -- Lifecycle
    -- =========================
                                 created_at          TIMESTAMP       NOT NULL DEFAULT NOW(),
                                 expires_at          TIMESTAMP,
                                 last_used_at        TIMESTAMP,
                                 revoked_at          TIMESTAMP,

    -- =========================
    -- Integration Metadata
    -- =========================
                                 integration_type    integration_type,
                                 base_url            VARCHAR(500),
                                 api_version         VARCHAR(20),
                                 timeout_seconds     INTEGER         NOT NULL DEFAULT 30,
                                 content_type        content_type,
                                 description         TEXT,

    -- =========================
    -- Resilience & Control
    -- =========================
                                 circuit_breaker_enabled BOOLEAN     NOT NULL DEFAULT FALSE,
                                 idempotency_enabled     BOOLEAN     NOT NULL DEFAULT FALSE,
                                 rate_limit              INTEGER     NOT NULL DEFAULT 100,
                                 cache_ttl_seconds       INTEGER     NOT NULL DEFAULT 60,

    -- =========================
    -- Webhooks
    -- =========================
                                 webhook_url         VARCHAR(500),
                                 webhook_secret      VARCHAR(500),

    -- =========================
    -- CONSTRAINTS
    -- =========================
                                 CONSTRAINT pk_api_keys PRIMARY KEY (id),

                                 CONSTRAINT uq_api_key_hash UNIQUE (key_hash),

                                 CONSTRAINT chk_key_prefix_format
                                     CHECK (key_prefix ~ '^eth1_(test|live)_'),

    CONSTRAINT chk_timeout_seconds
        CHECK (timeout_seconds BETWEEN 1 AND 300),

    CONSTRAINT chk_rate_limit
        CHECK (rate_limit BETWEEN 1 AND 100000),

    CONSTRAINT chk_base_url
        CHECK (base_url IS NULL OR base_url ~ '^https?://')
);

-- =========================
-- INDEXES
-- =========================
CREATE INDEX idx_api_keys_consumer_service
    ON public.api_keys (consumer_service);

CREATE INDEX idx_api_keys_agency_code
    ON public.api_keys (agency_code);

CREATE INDEX idx_api_keys_status
    ON public.api_keys (status);

CREATE INDEX idx_api_keys_environment
    ON public.api_keys (environment);

CREATE INDEX idx_api_keys_enabled
    ON public.api_keys (enabled);

-- =========================
-- COMMENTS
-- =========================
COMMENT ON COLUMN public.api_keys.key_hash
    IS 'SHA-256 hash of API key. Raw key is NEVER stored.';

COMMENT ON COLUMN public.api_keys.key_prefix
    IS 'Public identifier for UI/debugging (eth1_test_xxx / eth1_live_xxx).';

COMMENT ON COLUMN public.api_keys.client_secret
    IS 'Encrypted at rest. Never returned in API responses.';

COMMENT ON COLUMN public.api_keys.webhook_secret
    IS 'Used to sign webhook callbacks for verification.';

COMMENT ON TABLE public.api_keys
    IS 'API Key registry for secure inter-service authentication in Integration Platform.';