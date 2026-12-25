CREATE TABLE IF NOT EXISTS deals (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,title VARCHAR(200) NOT NULL,description VARCHAR(500),value DECIMAL(19,2),stage VARCHAR(30),customer_id BIGINT,assigned_to BIGINT,company_id VARCHAR(36),priority VARCHAR(50),expected_close_date DATE,type VARCHAR(30),lead_source VARCHAR(50),next_step VARCHAR(255),probability INTEGER,campaign_source VARCHAR(36),pipeline_name VARCHAR(100),pipeline_order INTEGER,
 is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME(6),created_by BIGINT,created_at DATETIME(6),updated_at DATETIME(6),pipeline_id BIGINT,account_id BIGINT,currency VARCHAR(3),closed_at DATETIME(6),row_version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS followups (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,deal_id BIGINT,type VARCHAR(20),notes VARCHAR(500) NOT NULL,scheduled_at DATETIME(6),completed BOOLEAN NOT NULL DEFAULT FALSE,assigned_to BIGINT,company_id VARCHAR(36),created_at DATETIME(6),is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME(6)
);
CREATE TABLE IF NOT EXISTS opportunities (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(200) NOT NULL,amount DECIMAL(19,2),probability INTEGER,source VARCHAR(50),customer_id BIGINT,assigned_to BIGINT,company_id VARCHAR(36),status VARCHAR(20),created_at DATETIME(6),updated_at DATETIME(6),is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME(6)
);
CREATE TABLE IF NOT EXISTS pipelines (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,name VARCHAR(100) NOT NULL,created_by BIGINT,created_at DATETIME(6),row_version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS pipeline_stages (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,pipeline_id BIGINT NOT NULL,code VARCHAR(30) NOT NULL,label VARCHAR(100) NOT NULL,probability INTEGER,closed BOOLEAN NOT NULL DEFAULT FALSE,won BOOLEAN NOT NULL DEFAULT FALSE,position INTEGER,
 CONSTRAINT uq_pipeline_stage UNIQUE(pipeline_id,code)
);
CREATE TABLE IF NOT EXISTS deal_stage_history (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,deal_id BIGINT,pipeline_id BIGINT,company_id VARCHAR(36),from_stage VARCHAR(30),to_stage VARCHAR(30),changed_by BIGINT,changed_at DATETIME(6),value DECIMAL(19,2),probability INTEGER,currency VARCHAR(3)
);
CREATE TABLE IF NOT EXISTS deal_creation_keys (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,request_key VARCHAR(100) NOT NULL,request_hash VARCHAR(64) NOT NULL,deal_id BIGINT NOT NULL,
 CONSTRAINT uq_deal_request UNIQUE(company_id,request_key)
);
CREATE TABLE IF NOT EXISTS sales_guard(id INTEGER PRIMARY KEY);
INSERT INTO sales_guard(id) SELECT 1 WHERE NOT EXISTS(SELECT id FROM sales_guard WHERE id=1);
