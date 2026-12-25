CREATE TABLE campaign_members (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,campaign_id BIGINT NOT NULL,module_key VARCHAR(20) NOT NULL,record_id BIGINT NOT NULL,email VARCHAR(254) NOT NULL,display_name VARCHAR(300),status VARCHAR(20) NOT NULL,created_at DATETIME,updated_at DATETIME,version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_campaign_member UNIQUE(company_id,campaign_id,module_key,record_id),CONSTRAINT fk_member_campaign FOREIGN KEY(campaign_id) REFERENCES campaigns(id)
);
CREATE TABLE campaign_runs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,campaign_id BIGINT NOT NULL,created_by BIGINT,idempotency_key VARCHAR(120) NOT NULL,request_hash VARCHAR(64) NOT NULL,subject VARCHAR(200) NOT NULL,body TEXT NOT NULL,status VARCHAR(30) NOT NULL,created_at DATETIME,updated_at DATETIME,version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_campaign_run_key UNIQUE(company_id,campaign_id,idempotency_key),CONSTRAINT fk_run_campaign FOREIGN KEY(campaign_id) REFERENCES campaigns(id)
);
CREATE TABLE campaign_deliveries (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,run_id BIGINT NOT NULL,member_id BIGINT NOT NULL,target VARCHAR(254) NOT NULL,status VARCHAR(30) NOT NULL,delivery_id BIGINT,error VARCHAR(500),attempts INTEGER NOT NULL DEFAULT 0,available_at DATETIME,created_at DATETIME,updated_at DATETIME,version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_campaign_delivery UNIQUE(run_id,member_id),CONSTRAINT fk_delivery_run FOREIGN KEY(run_id) REFERENCES campaign_runs(id),CONSTRAINT fk_delivery_member FOREIGN KEY(member_id) REFERENCES campaign_members(id)
);
CREATE INDEX idx_campaign_delivery_ready ON campaign_deliveries(status,available_at);
CREATE INDEX idx_campaign_member_scope ON campaign_members(company_id,campaign_id,status);
