CREATE TABLE IF NOT EXISTS crm_records (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, company_id VARCHAR(36) NOT NULL, module_key VARCHAR(64) NOT NULL, display_name VARCHAR(300) NOT NULL,
 data_json LONGTEXT NOT NULL, search_text LONGTEXT, assigned_to BIGINT NOT NULL, created_by BIGINT NOT NULL, is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
 created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL, deleted_at TIMESTAMP NULL, conversion_key VARCHAR(180) UNIQUE, version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_record_scope ON crm_records(company_id,module_key,is_deleted);
CREATE TABLE IF NOT EXISTS crm_record_fields (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,record_id BIGINT NOT NULL,field_key VARCHAR(64) NOT NULL,text_value VARCHAR(500),number_value DECIMAL(28,8),date_value TIMESTAMP NULL,
 CONSTRAINT uq_record_field UNIQUE(record_id,field_key),CONSTRAINT fk_record_field FOREIGN KEY(record_id) REFERENCES crm_records(id)
);
CREATE INDEX idx_record_field_search ON crm_record_fields(field_key,text_value);
CREATE TABLE IF NOT EXISTS crm_outbox (
 id VARCHAR(36) PRIMARY KEY,company_id VARCHAR(36) NOT NULL,entity_type VARCHAR(64) NOT NULL,entity_id BIGINT NOT NULL,trigger_event VARCHAR(32) NOT NULL,
 data_json LONGTEXT NOT NULL,status VARCHAR(20) NOT NULL,attempts INTEGER NOT NULL DEFAULT 0,available_at TIMESTAMP NOT NULL,claimed_at TIMESTAMP NULL,last_error VARCHAR(500),created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_outbox_ready ON crm_outbox(status,available_at);
CREATE TABLE IF NOT EXISTS crm_audit_entries (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,module_key VARCHAR(64) NOT NULL,record_id BIGINT NOT NULL,actor_id BIGINT NOT NULL,action VARCHAR(32) NOT NULL,description VARCHAR(500),created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_audit_scope ON crm_audit_entries(company_id,module_key,record_id);
