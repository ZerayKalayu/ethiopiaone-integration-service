-- V19__create_user_workflow_roles.sql
-- Stores which workflow roles each user holds. One row per user-role pair.
-- Replaces the YAML user-workflow-roles config for runtime role lookups.

CREATE TABLE public.user_workflow_roles (
    id              UUID            NOT NULL DEFAULT gen_random_uuid(),
    username        VARCHAR(100)    NOT NULL,
    workflow_role   VARCHAR(50)     NOT NULL,
    display_name    VARCHAR(200),
    email           VARCHAR(255),
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_user_workflow_roles
        PRIMARY KEY (id),

    CONSTRAINT uq_user_workflow_roles
        UNIQUE (username, workflow_role)
);

CREATE INDEX idx_user_workflow_roles_username
    ON public.user_workflow_roles (username);

CREATE INDEX idx_user_workflow_roles_role
    ON public.user_workflow_roles (workflow_role);

-- Seed data: current YAML user-workflow-roles mapping
INSERT INTO public.user_workflow_roles (username, workflow_role, display_name, email) VALUES
('admin',        'RECEPTIONIST',     'Administrator',    'admin@ethiopiaone.gov.et'),
('admin',        'REVIEWER',         'Administrator',    'admin@ethiopiaone.gov.et'),
('admin',        'PAYMENT_OFFICER',  'Administrator',    'admin@ethiopiaone.gov.et'),
('admin',        'SUPERVISOR',       'Administrator',    'admin@ethiopiaone.gov.et'),
('admin',        'SUPER_ADMIN',      'Administrator',    'admin@ethiopiaone.gov.et'),
('receptionist', 'RECEPTIONIST',     'Receptionist',     'receptionist@ethiopiaone.gov.et'),
('reviewer',     'REVIEWER',         'Reviewer',         'reviewer@ethiopiaone.gov.et'),
('payment',      'PAYMENT_OFFICER',  'Payment Officer',  'payment@ethiopiaone.gov.et'),
('supervisor',   'SUPERVISOR',       'Supervisor',       'supervisor@ethiopiaone.gov.et'),
('citizen',      'CITIZEN',          'Abebe Kebede',     'abebe@gmail.com');
