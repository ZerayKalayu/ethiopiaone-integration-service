-- Feedback loop: application comments, info requests, and linking submission files to request items
CREATE TABLE application_comment (
  id UUID PRIMARY KEY,
  application_id UUID NOT NULL REFERENCES citizen_application(id),
  task_id UUID NULL REFERENCES wf_task(id),
  author_id VARCHAR(100) NOT NULL,
  author_role VARCHAR(50) NOT NULL,
  visibility VARCHAR(20) NOT NULL CHECK (visibility IN ('INTERNAL','CITIZEN_VISIBLE')),
  type VARCHAR(30) NOT NULL CHECK (type IN ('COMMENT','INFO_REQUEST','CITIZEN_RESPONSE','SYSTEM')),
  body TEXT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_app_comment_app ON application_comment(application_id, created_at);
CREATE INDEX idx_app_comment_task ON application_comment(task_id);

CREATE TABLE info_request (
  id UUID PRIMARY KEY,
  application_id UUID NOT NULL REFERENCES citizen_application(id),
  task_id UUID NULL REFERENCES wf_task(id),
  requested_by VARCHAR(100) NOT NULL,
  status VARCHAR(20) NOT NULL CHECK (status IN ('OPEN','FULFILLED','CANCELLED')),
  due_date TIMESTAMP NULL,
  created_at TIMESTAMP NOT NULL DEFAULT NOW(),
  fulfilled_at TIMESTAMP NULL
);
CREATE INDEX idx_info_request_app ON info_request(application_id, status);

CREATE TABLE info_request_item (
  id UUID PRIMARY KEY,
  info_request_id UUID NOT NULL REFERENCES info_request(id) ON DELETE CASCADE,
  kind VARCHAR(30) NOT NULL CHECK (kind IN ('DOCUMENT','PAYMENT','FIELD_CORRECTION')),
  label VARCHAR(255) NOT NULL,
  document_type_code VARCHAR(100) NULL,
  amount NUMERIC(19,2) NULL,
  currency VARCHAR(10) NULL DEFAULT 'ETB',
  required BOOLEAN NOT NULL DEFAULT TRUE,
  fulfilled BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_info_request_item_req ON info_request_item(info_request_id);

CREATE TABLE info_request_item_file (
  info_request_item_id UUID NOT NULL REFERENCES info_request_item(id) ON DELETE CASCADE,
  submission_file_id UUID NOT NULL REFERENCES submission_file(id) ON DELETE RESTRICT,
  linked_at TIMESTAMP NOT NULL DEFAULT NOW(),
  PRIMARY KEY (info_request_item_id, submission_file_id)
);
