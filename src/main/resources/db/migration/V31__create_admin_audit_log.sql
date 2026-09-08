-- V31: Admin audit trail for process deployment / binding / lifecycle actions

CREATE TABLE admin_audit_log (
    id          BIGSERIAL PRIMARY KEY,
    actor       VARCHAR(100),
    action      VARCHAR(50)  NOT NULL,
    target_type VARCHAR(50)  NOT NULL,
    target_id   VARCHAR(255),
    detail      TEXT,
    created_at  TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_admin_audit_log_action     ON admin_audit_log (action);
CREATE INDEX idx_admin_audit_log_target     ON admin_audit_log (target_type, target_id);
CREATE INDEX idx_admin_audit_log_created_at ON admin_audit_log (created_at);
