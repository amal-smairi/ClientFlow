CREATE TABLE crm_record_shares (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 company_id VARCHAR(36) NOT NULL,
 module_key VARCHAR(64) NOT NULL,
 record_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL,
 access_level VARCHAR(8) NOT NULL,
 created_by BIGINT NOT NULL,
 created_at TIMESTAMP NOT NULL,
 CONSTRAINT uq_record_share UNIQUE(company_id,module_key,record_id,user_id)
);
CREATE INDEX idx_record_share_reader ON crm_record_shares(company_id,module_key,user_id,access_level);
