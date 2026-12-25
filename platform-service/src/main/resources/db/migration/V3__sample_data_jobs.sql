CREATE TABLE sample_data_jobs (
 company_id VARCHAR(36) PRIMARY KEY,
 action VARCHAR(16) NOT NULL,
 status VARCHAR(24) NOT NULL,
 requested_by BIGINT NOT NULL,
 attempts INTEGER NOT NULL DEFAULT 0,
 available_at TIMESTAMP NOT NULL,
 claimed_at TIMESTAMP,
 result_json LONGTEXT,
 last_error VARCHAR(500),
 updated_at TIMESTAMP NOT NULL
);
