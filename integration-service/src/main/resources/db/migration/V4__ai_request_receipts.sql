CREATE TABLE ai_request_receipts (
 id VARCHAR(36) PRIMARY KEY,
 company_id VARCHAR(36) NOT NULL,
 owner_id BIGINT NOT NULL,
 request_key VARCHAR(128) NOT NULL,
 request_hash VARCHAR(64) NOT NULL,
 task VARCHAR(24) NOT NULL,
 mode VARCHAR(16) NOT NULL,
 model VARCHAR(100),
 status VARCHAR(32) NOT NULL,
 output_text LONGTEXT,
 input_tokens BIGINT NOT NULL DEFAULT 0,
 output_tokens BIGINT NOT NULL DEFAULT 0,
 error_message VARCHAR(500),
 created_at TIMESTAMP NOT NULL,
 completed_at TIMESTAMP,
 CONSTRAINT uq_ai_user_request UNIQUE(company_id,owner_id,request_key)
);
