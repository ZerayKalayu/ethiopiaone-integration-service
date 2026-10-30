-- Cleanup: keep only the highest-version DRAFT per (service_id, service_type).
WITH ranked AS (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY service_id, COALESCE(service_type, '')
               ORDER BY version DESC, id DESC
           ) AS rn
    FROM form_definition
    WHERE status = 'DRAFT'
)
UPDATE form_definition f
SET status = 'RETIRED', updated_at = now()
FROM ranked r
WHERE f.id = r.id AND r.rn > 1;

-- At most one DRAFT per (service, type), matching how Save selects an existing draft.
CREATE UNIQUE INDEX IF NOT EXISTS uq_form_definition_service_type_draft
    ON form_definition (service_id, COALESCE(service_type, ''))
    WHERE status = 'DRAFT';
