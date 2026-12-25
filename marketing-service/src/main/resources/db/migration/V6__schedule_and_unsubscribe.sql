ALTER TABLE campaign_runs ADD COLUMN scheduled_at DATETIME;
ALTER TABLE campaign_deliveries ADD COLUMN unsubscribe_url VARCHAR(2048);
CREATE TABLE campaign_suppressions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,email VARCHAR(254) NOT NULL,status VARCHAR(20) NOT NULL,attempts INTEGER NOT NULL DEFAULT 0,available_at DATETIME,created_at DATETIME,registered_at DATETIME,error VARCHAR(500),version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_campaign_suppression UNIQUE(company_id,email)
);
CREATE INDEX idx_campaign_suppression_ready ON campaign_suppressions(status,available_at);
