CREATE TABLE IF NOT EXISTS notifications (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, type VARCHAR(20) NOT NULL, company_id VARCHAR(36), idempotency_key VARCHAR(190), created_by BIGINT, delivery_id BIGINT, version BIGINT,
 title VARCHAR(200) NOT NULL, message TEXT, recipient_email VARCHAR(255), recipient_phone VARCHAR(255), recipient_user_id BIGINT, status VARCHAR(20), source VARCHAR(255),
 reference_type VARCHAR(255), reference_id BIGINT, sent_at TIMESTAMP, read_at TIMESTAMP, retry_count INTEGER DEFAULT 0, error_message TEXT,
 is_deleted BOOLEAN NOT NULL DEFAULT FALSE, deleted_at TIMESTAMP, updated_at TIMESTAMP, created_at TIMESTAMP);
