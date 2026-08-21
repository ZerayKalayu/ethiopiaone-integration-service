-- V6__create_api_key_access_logs.sql

-- Add endpoint scoping to existing api_keys table
ALTER TABLE public.api_keys
    ADD COLUMN IF NOT EXISTS allowed_endpoints TEXT DEFAULT NULL;

COMMENT ON COLUMN public.api_keys.allowed_endpoints
    IS 'Comma-separated endpoint prefixes. NULL = all endpoints allowed. '
       'Example: /api/v1/citizens,/api/v1/service-requests';

-- Access log table
CREATE TABLE public.api_key_access_logs (
                                            id                  UUID            NOT NULL,
                                            api_key_hash        VARCHAR(64)     NOT NULL,
                                            key_prefix          VARCHAR(20)     NOT NULL,
                                            consumer_service    VARCHAR(100)    NOT NULL,
                                            endpoint            VARCHAR(500)    NOT NULL,
                                            http_method         VARCHAR(10)     NOT NULL,
                                            client_ip           VARCHAR(50),
                                            response_status     INTEGER         NOT NULL,
                                            response_time_ms    BIGINT          NOT NULL,
                                            timestamp           TIMESTAMP       NOT NULL DEFAULT NOW(),

                                            CONSTRAINT pk_api_key_access_logs PRIMARY KEY (id)
);

CREATE INDEX idx_log_key_hash
    ON public.api_key_access_logs (api_key_hash);
CREATE INDEX idx_log_timestamp
    ON public.api_key_access_logs (timestamp DESC);
CREATE INDEX idx_log_consumer
    ON public.api_key_access_logs (consumer_service);
CREATE INDEX idx_log_endpoint
    ON public.api_key_access_logs (endpoint);

COMMENT ON TABLE public.api_key_access_logs
    IS 'Audit log of every API key usage. '
       'Append-only — never update or delete rows.';