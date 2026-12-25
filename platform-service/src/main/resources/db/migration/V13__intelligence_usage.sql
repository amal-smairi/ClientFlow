CREATE TABLE intelligence_usage (
 id VARCHAR(36) PRIMARY KEY,
 company_id VARCHAR(36) NOT NULL,
 user_id BIGINT NOT NULL,
 capability VARCHAR(40) NOT NULL,
 module_key VARCHAR(64),
 record_id BIGINT,
 status VARCHAR(40) NOT NULL,
 engine VARCHAR(80) NOT NULL,
 created_at TIMESTAMP NOT NULL
);
CREATE INDEX idx_intelligence_usage ON intelligence_usage(company_id,user_id,created_at);
