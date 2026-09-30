-- V43: two parity fixes that a from-empty replay was still not producing.
--
-- V42 closed the four objects that hand-patched development databases carried and
-- the chain did not. Replaying V1..V42 from an empty database through Flyway 10.15.0
-- now succeeds end to end (42/42, "now at version v42") and Hibernate 6.5.3
-- ddl-auto=validate passes against the result. But a column-by-column comparison of
-- that fresh replay against the development database still showed differences that
-- no migration accounts for. This migration closes the two that are unambiguous.
--
--   1. api_keys.status / environment / integration_type / content_type
--      V4 declares these with the PostgreSQL enum types created by V1, so a fresh
--      database gets native enum columns. Every long-lived database has had them
--      hand-converted to plain varchar. The entities require varchar and say so:
--      CitizenApplicationJpaEntity declares "Plain VARCHAR - NOT a custom PG enum
--      type ... Avoids the PostgreSQL custom-enum casting bug", and ApiKeyJpaEntity
--      maps all four with @Enumerated(EnumType.STRING) and no columnDefinition.
--      A fresh database therefore produced the exact column type the code comments
--      warn against. This converts them to the same varchar widths the development
--      databases use, so a fresh database matches them.
--
--      The DEFAULTs are reset to plain literals at the same time. On the development
--      databases the columns are varchar but the defaults are still enum-typed
--      ('ACTIVE'::api_key_status, 'TEST'::api_key_environment), which leaves the
--      columns depending on enum types the application no longer uses. Both forms
--      produce the same values; dropping the dependency is the point. Databases
--      that already have varchar columns are left untouched, default included.
--
--   2. citizen_applications.application_id has no index in the chain.
--      The index idx_citizen_app_application_id exists on the development databases
--      and predates V40, but no migration ever created it, so a fresh database did
--      not get it. uploaded_documents.application_id resolves against this column,
--      so the index is load-bearing rather than cosmetic.
--
-- Deliberately NOT addressed here: the nullability of nine citizen_applications
-- columns. The chain and CitizenApplicationJpaEntity AGREE that full_name,
-- phone_number, email, region, application_number, application_status, applicant_info,
-- service_form_data and uploaded_documents are NOT NULL, and the development
-- databases have drifted to nullable while holding 37 rows that violate that
-- (34 with a null region, plus APP-2026-275676 with null full_name, phone_number,
-- email and region). The development database is the outlier here, not the chain,
-- so relaxing the chain to match it would entrench the drift. Converging dev onto
-- the chain is a data decision that needs those 37 rows cleaned first, and belongs
-- in its own change. Hibernate's validate does not check nullability, which is why
-- this divergence has stayed invisible.

-- ── 1. api_keys enum columns -> varchar ───────────────────────────────────────
-- Guarded on the column's actual type, so this is a no-op on any database that has
-- already been converted (including the development databases) and the correct
-- forward step on a fresh one. USING <col>::text is lossless: every value stored in
-- an enum column is by construction a valid label of that enum.
DO $$
DECLARE
    target   RECORD;
    col_name TEXT;
    col_type TEXT;
BEGIN
    FOR target IN
        SELECT * FROM (VALUES
            ('status',           30, 'ACTIVE'),
            ('environment',      30, 'TEST'),
            ('integration_type', 50, NULL),
            ('content_type',     50, NULL)
        ) AS t(col, width, default_literal)
    LOOP
        col_name := target.col;

        SELECT format_type(a.atttypid, a.atttypmod)
          INTO col_type
          FROM pg_attribute a
          JOIN pg_class c ON c.oid = a.attrelid
         WHERE c.relname = 'api_keys'
           AND a.attname = col_name
           AND a.attnum > 0
           AND NOT a.attisdropped;

        IF col_type IS NULL THEN
            RAISE NOTICE 'api_keys.% does not exist, skipping', col_name;
        ELSIF col_type LIKE 'character varying%' OR col_type = 'text' THEN
            RAISE NOTICE 'api_keys.% is already %, skipping', col_name, col_type;
        ELSE
            RAISE NOTICE 'api_keys.% is % -- converting to varchar(%)',
                col_name, col_type, target.width;

            -- Drop the enum-typed default first: it cannot survive the type change.
            EXECUTE format('ALTER TABLE public.api_keys ALTER COLUMN %I DROP DEFAULT', col_name);
            EXECUTE format('ALTER TABLE public.api_keys ALTER COLUMN %I TYPE varchar(%s) USING %I::text',
                col_name, target.width, col_name);

            -- Restore as a plain literal so the column no longer depends on the
            -- enum type. Columns that never had a default get none back.
            IF target.default_literal IS NOT NULL THEN
                EXECUTE format('ALTER TABLE public.api_keys ALTER COLUMN %I SET DEFAULT %L',
                    col_name, target.default_literal);
            END IF;
        END IF;
    END LOOP;
END $$;

-- ── 2. index on citizen_applications.application_id ──────────────────────────
CREATE INDEX IF NOT EXISTS idx_citizen_app_application_id
    ON public.citizen_applications (application_id);
