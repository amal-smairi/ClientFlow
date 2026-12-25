CREATE TABLE email_messages (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,owner_user_id BIGINT NOT NULL,idempotency_key VARCHAR(120) NOT NULL,request_hash VARCHAR(64) NOT NULL,recipient VARCHAR(254) NOT NULL,cc_json TEXT,bcc_json TEXT,subject VARCHAR(500) NOT NULL,body MEDIUMTEXT NOT NULL,html BOOLEAN NOT NULL DEFAULT FALSE,
 reference_module VARCHAR(30),reference_id BIGINT,scheduled_at DATETIME,status VARCHAR(32) NOT NULL,delivery_id BIGINT,error VARCHAR(500),attempts INTEGER NOT NULL DEFAULT 0,available_at DATETIME,created_at DATETIME,updated_at DATETIME,version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_email_message_key UNIQUE(company_id,idempotency_key)
);
CREATE INDEX idx_message_ready ON email_messages(status,available_at);
CREATE INDEX idx_message_owner ON email_messages(company_id,owner_user_id,created_at);
