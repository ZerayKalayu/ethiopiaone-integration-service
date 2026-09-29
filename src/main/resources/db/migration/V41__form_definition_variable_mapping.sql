ALTER TABLE public.form_definition
    ADD COLUMN variable_mapping JSONB NULL;

CREATE INDEX idx_form_definition_variable_mapping
    ON public.form_definition USING GIN (variable_mapping);
