CREATE TABLE IF NOT EXISTS integration_connections (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, company_id VARCHAR(36) NOT NULL, provider VARCHAR(40) NOT NULL, label VARCHAR(255), mode VARCHAR(16) NOT NULL, state VARCHAR(32) NOT NULL,
 enabled BOOLEAN NOT NULL DEFAULT FALSE, last_tested_at TIMESTAMP, last_error VARCHAR(500), updated_at TIMESTAMP, version BIGINT,
 CONSTRAINT uq_connection_company_provider UNIQUE(company_id,provider));
CREATE TABLE IF NOT EXISTS integration_deliveries (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, company_id VARCHAR(36) NOT NULL, idempotency_key VARCHAR(190) NOT NULL, request_hash VARCHAR(64) NOT NULL, provider VARCHAR(40) NOT NULL,
 status VARCHAR(32) NOT NULL, target VARCHAR(255), error_message VARCHAR(500), http_status INTEGER, created_at TIMESTAMP, completed_at TIMESTAMP,
 CONSTRAINT uq_delivery_company_key UNIQUE(company_id,idempotency_key));
