-- V42: close the schema gaps that only hand-patched databases ever had.
--
-- Three objects were mapped or referenced by the application but created by no
-- migration. They exist on long-lived development databases because someone ran
-- the DDL by hand, so the Flyway chain could not be replayed from an empty
-- database and no new environment could be provisioned:
--
--   1. citizen_applications.application_id -- mapped by
--      CitizenApplicationJpaEntity, and read by the V21 backfill, but never
--      created. V21 is now guarded (see V21) because this migration runs after
--      it; the column itself is created here.
--
--   2. citizen_applications.review_comment -- mapped by
--      CitizenApplicationJpaEntity but never created. With
--      spring.jpa.hibernate.ddl-auto=validate a replayed database failed
--      Hibernate schema validation on this column.
--
--   3. public_organization MOR (ac06f126-...) -- referenced as the org_id of
--      TAX_COLLECTION by V37, but never created. V37 now seeds it; this
--      migration repeats the insert so a database that already ran the old V37
--      still converges on the same state.
--
--   4. citizen_application_status_histories.application_id -- created under that
--      name by V11, but CitizenApplicationStatusHistoryEntity maps it as
--      citizen_application_id. The development databases were renamed by hand.
--      With ddl-auto=validate a replayed database failed schema validation.
--
-- Every statement below is guarded, so this is a no-op on databases that already
-- have these objects and the correct forward step on the ones that do not.

-- ── 1. citizen_applications.application_id ───────────────────────────────────
-- The business-facing identifier, distinct from the internal primary key `id`
-- (renamed from internal_id by V13). uploaded_documents.application_id resolves
-- against this column, not against `id`.
ALTER TABLE public.citizen_applications
    ADD COLUMN IF NOT EXISTS application_id UUID NULL;

-- ── 2. citizen_applications.review_comment ───────────────────────────────────
ALTER TABLE public.citizen_applications
    ADD COLUMN IF NOT EXISTS review_comment TEXT NULL;

-- ── 3. MOR organization backing the TAX_COLLECTION service ───────────────────
INSERT INTO public.public_organization (id, code, name, description, is_active)
VALUES
    ('ac06f126-6578-41af-93f6-42069090e27f', 'MOR', 'Ministry of Revenues', 'Ministry of Revenues', TRUE)
ON CONFLICT (code) DO NOTHING;

-- ── 4. Backfill application_id for pre-existing rows ─────────────────────────
-- The column was nullable and never populated, so existing applications carry a
-- NULL business identifier. Derive it from the primary key so the value is
-- stable, unique and consistent with what the hand-patched databases used.
-- Written as an UPDATE rather than a column default so the backfill is explicit
-- and re-running the chain is harmless.
UPDATE public.citizen_applications
SET application_id = id
WHERE application_id IS NULL;

-- ── 5. citizen_application_status_histories.application_id ───────────────────
-- V11 created the column as `application_id`; the entity and every long-lived
-- database use `citizen_application_id`. Renaming rather than adding a column
-- keeps the NOT NULL constraint and lets PostgreSQL rewrite the existing
-- fk_status_history_application foreign key to the new name automatically.
-- Guarded so it is a no-op where the rename already happened by hand.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'citizen_application_status_histories'
          AND column_name = 'application_id'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'citizen_application_status_histories'
          AND column_name = 'citizen_application_id'
    ) THEN
        ALTER TABLE public.citizen_application_status_histories
            RENAME COLUMN application_id TO citizen_application_id;
    END IF;
END
$$;
