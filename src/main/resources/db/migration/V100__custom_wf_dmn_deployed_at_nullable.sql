-- Allow NULL deployed_at for DRAFT rows (published rows always set it).
ALTER TABLE public.custom_wf_dmn
    ALTER COLUMN deployed_at DROP NOT NULL;