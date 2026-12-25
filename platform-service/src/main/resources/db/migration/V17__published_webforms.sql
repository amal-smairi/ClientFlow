-- Additive capability state. Generic webform records remain editable drafts.
CREATE TABLE webform_publications (
 id VARCHAR(36) PRIMARY KEY,
 company_id VARCHAR(100) NOT NULL,
 record_id BIGINT NOT NULL,
 public_token VARCHAR(64) NOT NULL,
 enabled BOOLEAN NOT NULL DEFAULT FALSE,
 published_version INT NOT NULL,
 publisher_id BIGINT NOT NULL,
 target_module VARCHAR(64) NOT NULL,
 api_path VARCHAR(200) NOT NULL,
 snapshot_json LONGTEXT NOT NULL,
 created_at TIMESTAMP NOT NULL,
 updated_at TIMESTAMP NOT NULL,
 CONSTRAINT uq_webform_record UNIQUE(company_id,record_id),
 CONSTRAINT uq_webform_token UNIQUE(public_token)
);
CREATE TABLE webform_versions (
 publication_id VARCHAR(36) NOT NULL,
 published_version INT NOT NULL,
 publisher_id BIGINT NOT NULL,
 snapshot_json LONGTEXT NOT NULL,
 created_at TIMESTAMP NOT NULL,
 PRIMARY KEY(publication_id,published_version)
);
CREATE TABLE webform_submissions (
 id VARCHAR(36) PRIMARY KEY,
 publication_id VARCHAR(36) NOT NULL,
 company_id VARCHAR(100) NOT NULL,
 published_version INT NOT NULL,
 publisher_id BIGINT NOT NULL,
 target_module VARCHAR(64) NOT NULL,
 api_path VARCHAR(200) NOT NULL,
 request_key VARCHAR(128) NOT NULL,
 request_hash VARCHAR(64) NOT NULL,
 values_json LONGTEXT NOT NULL,
 payload_json LONGTEXT NOT NULL,
 snapshot_json LONGTEXT NOT NULL,
 consent_at TIMESTAMP NOT NULL,
 status VARCHAR(24) NOT NULL,
 attempts INT NOT NULL DEFAULT 0,
 available_at TIMESTAMP NOT NULL,
 lease_token VARCHAR(36),
 claimed_at TIMESTAMP,
 request_phase VARCHAR(24) NOT NULL DEFAULT 'WAITING',
 source_record_id BIGINT,
 error_code VARCHAR(64),
 error_message VARCHAR(1000),
 created_at TIMESTAMP NOT NULL,
 updated_at TIMESTAMP NOT NULL,
 CONSTRAINT uq_webform_submission_key UNIQUE(publication_id,request_key)
);
CREATE INDEX ix_webform_submission_due ON webform_submissions(status,available_at);
CREATE INDEX ix_webform_submission_form ON webform_submissions(publication_id,created_at);
CREATE TABLE webform_rate_limits (
 bucket_key VARCHAR(64) PRIMARY KEY,
 request_count INT NOT NULL,
 expires_at TIMESTAMP NOT NULL
);
