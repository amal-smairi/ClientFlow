CREATE TABLE crm_creation_receipts (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 company_id VARCHAR(36) NOT NULL,
 user_id BIGINT NOT NULL,
 request_path VARCHAR(200) NOT NULL,
 request_key VARCHAR(128) NOT NULL,
 request_hash VARCHAR(64) NOT NULL,
 record_id BIGINT,
 created_at TIMESTAMP NOT NULL,
 CONSTRAINT uq_creation_request UNIQUE(company_id,user_id,request_path,request_key)
);
