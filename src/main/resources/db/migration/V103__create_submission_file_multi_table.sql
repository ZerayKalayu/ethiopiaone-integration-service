-- V103__create_submission_file_multi_table.sql
-- Multi-file upload ledger for the citizen apply page.
--
-- One row per file attached to one form field of one application. The apply
-- page uses it to list and delete files before the citizen submits; on submit
-- the same references travel in the payload's `uploadedDocuments` and become
-- rows in `uploaded_documents`, which is what the reviewer screens read.
--
-- `submission_id` is the client-generated application UUID
-- (citizen_applications.application_id), so there is deliberately no foreign
-- key: files are uploaded before the application row exists.

CREATE TABLE public.submission_file_multi (
    id                  UUID            NOT NULL,
    submission_id       UUID            NOT NULL,
    field_key           VARCHAR(200)    NOT NULL,
    original_name       VARCHAR(500)    NOT NULL,
    stored_name         VARCHAR(500)    NOT NULL,
    mime_type           VARCHAR(100),
    size_bytes          BIGINT          NOT NULL DEFAULT 0,
    checksum_sha256     VARCHAR(64),
    uploaded_by         VARCHAR(100),
    created_at          TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_submission_file_multi PRIMARY KEY (id)
);

CREATE INDEX idx_submission_file_multi_sub
    ON public.submission_file_multi (submission_id);

CREATE INDEX idx_submission_file_multi_field
    ON public.submission_file_multi (submission_id, field_key);

CREATE INDEX idx_submission_file_multi_checksum
    ON public.submission_file_multi (checksum_sha256);

COMMENT ON TABLE public.submission_file_multi IS
    'Multi-file upload ledger: one row per file attached to one form field of one application (uploaded_documents is filled on submit).';

COMMENT ON COLUMN public.submission_file_multi.submission_id IS
    'citizen_applications.application_id (client-generated UUID, so no FK).';

COMMENT ON COLUMN public.submission_file_multi.field_key IS
    'The form field key this file belongs to, e.g. passportPhoto or supportingDocs.';

COMMENT ON COLUMN public.submission_file_multi.stored_name IS
    'The MinIO object key the file is stored under.';

COMMENT ON COLUMN public.submission_file_multi.checksum_sha256 IS
    'SHA-256 hex digest of the content, used to reject duplicate attachments.';
