-- V104: explicit field ordering for a published/draft form.
--
-- FormDefinitionJpaEntity has carried a `fieldOrder` component since 2b61db6
-- ("enhance dynamic forms and workflow orchestration") but the column was never
-- created and hibernate.ddl-auto is `validate`, so the application failed to
-- start against any schema built from these migrations.
--
-- The value is the designer-authored sequence of `properties` keys. NULL means
-- "fall back to the JSON properties insertion order", which is what pre-V104
-- rows get.

ALTER TABLE public.form_definition
    ADD COLUMN IF NOT EXISTS field_order jsonb;

COMMENT ON COLUMN public.form_definition.field_order IS
    'Designer-authored field key order within fields.properties; NULL falls back to JSON insertion order';
