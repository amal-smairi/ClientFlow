CREATE TABLE IF NOT EXISTS workflow_events (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, company_id VARCHAR(36) NOT NULL, event_id VARCHAR(120) NOT NULL, payload_hash VARCHAR(64) NOT NULL, received_at TIMESTAMP,
 CONSTRAINT uq_workflow_event UNIQUE(company_id,event_id));
