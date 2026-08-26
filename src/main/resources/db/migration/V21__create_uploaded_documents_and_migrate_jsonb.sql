-- V21__create_uploaded_documents_and_migrate_jsonb.sql
-- Create uploaded_documents table and migrate existing JSONB data

-- ── 1. Create uploaded_documents table ────────────────────────────────────────

CREATE TABLE public.uploaded_documents (
    id                  UUID            NOT NULL,
    application_id      UUID            NOT NULL,
    original_filename   VARCHAR(500)    NOT NULL,
    content_type        VARCHAR(100),
    size                BIGINT          NOT NULL DEFAULT 0,
    bucket_name         VARCHAR(100)    NOT NULL DEFAULT 'citizen-docs',
    object_name         VARCHAR(500)    NOT NULL,
    storage_url         TEXT,
    uploaded_at         TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_uploaded_documents PRIMARY KEY (id)
);

CREATE INDEX idx_uploaded_doc_app_id
    ON public.uploaded_documents (application_id);

CREATE INDEX idx_uploaded_doc_object_name
    ON public.uploaded_documents (object_name);

-- ── 2. Migrate existing JSONB data into uploaded_documents ────────────────────

INSERT INTO public.uploaded_documents (
    id,
    application_id,
    original_filename,
    content_type,
    size,
    bucket_name,
    object_name,
    storage_url,
    uploaded_at
)
SELECT
    (doc ->> 'id')::UUID                                          AS id,
    ca.application_id                                              AS application_id,
    COALESCE(doc ->> 'originalFileName', 'unknown.pdf')            AS original_filename,
    doc ->> 'contentType'                                          AS content_type,
    COALESCE((doc ->> 'size')::BIGINT, 0)                         AS size,
    'citizen-docs'                                                 AS bucket_name,
    CASE
        WHEN doc ->> 'storageUrl' LIKE '%citizen-docs/%' THEN
            substring(doc ->> 'storageUrl' FROM 'citizen-docs/([^?]+)')
        ELSE
            'applications/' || ca.application_id::TEXT || '-'
                || COALESCE(doc ->> 'originalFileName', 'unknown.pdf')
    END                                                            AS object_name,
    doc ->> 'storageUrl'                                           AS storage_url,
    ca.submitted_at                                                AS uploaded_at
FROM
    public.citizen_applications ca,
    jsonb_array_elements(ca.uploaded_documents) AS doc
WHERE
    ca.application_id IS NOT NULL
    AND ca.uploaded_documents IS NOT NULL
    AND ca.uploaded_documents != '[]'::jsonb
    AND ca.uploaded_documents != 'null'::jsonb
ON CONFLICT (id) DO NOTHING;

-- ── 3. Comments ──────────────────────────────────────────────────────────────

COMMENT ON TABLE public.uploaded_documents
    IS 'Stable document metadata — replaces JSONB array in citizen_applications. '
       'objectName is the MinIO storage key (never expires). '
       'storageUrl is kept for backward compatibility but may be null for new uploads.';

COMMENT ON COLUMN public.uploaded_documents.object_name
    IS 'MinIO object key, e.g. applications/UUID-filename.pdf — used for download/delete';

COMMENT ON COLUMN public.uploaded_documents.storage_url
    IS 'Legacy field from JSONB migration. May be a pre-signed URL that has expired. '
       'New uploads should leave this null.';
