CREATE TABLE IF NOT EXISTS bulk_import_jobs (
 id VARCHAR(36) PRIMARY KEY,company_id VARCHAR(36) NOT NULL,owner_id BIGINT NOT NULL,module_key VARCHAR(64) NOT NULL,api_path VARCHAR(200) NOT NULL,
 duplicate_mode VARCHAR(10) NOT NULL,match_fields_json TEXT NOT NULL,request_key VARCHAR(128) NOT NULL,request_hash VARCHAR(64) NOT NULL,
 status VARCHAR(32) NOT NULL,total_rows INTEGER NOT NULL,cancel_requested BOOLEAN NOT NULL DEFAULT FALSE,
 lease_token VARCHAR(36),claimed_at DATETIME(6),available_at DATETIME(6) NOT NULL,last_error VARCHAR(300),created_at DATETIME(6) NOT NULL,updated_at DATETIME(6) NOT NULL,
 CONSTRAINT uq_import_request UNIQUE(company_id,owner_id,request_key)
);
CREATE INDEX idx_import_owner ON bulk_import_jobs(company_id,owner_id,created_at);
CREATE INDEX idx_import_ready ON bulk_import_jobs(status,available_at,claimed_at);
CREATE TABLE IF NOT EXISTS bulk_import_items (
 job_id VARCHAR(36) NOT NULL,row_index INTEGER NOT NULL,row_json LONGTEXT NOT NULL,status VARCHAR(20) NOT NULL,
 attempts INTEGER NOT NULL DEFAULT 0,request_phase VARCHAR(16) NOT NULL DEFAULT 'MATCHING',record_id BIGINT,error_code VARCHAR(64),error_message VARCHAR(300),updated_at DATETIME(6) NOT NULL,
 PRIMARY KEY(job_id,row_index),CONSTRAINT fk_import_item_job FOREIGN KEY(job_id) REFERENCES bulk_import_jobs(id)
);
CREATE INDEX idx_import_item_state ON bulk_import_items(job_id,status,row_index);
