CREATE TABLE IF NOT EXISTS workflow_rules (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, company_id VARCHAR(36), name VARCHAR(200) NOT NULL, description VARCHAR(500), entity_type VARCHAR(50) NOT NULL, trigger_event VARCHAR(50) NOT NULL,
 condition_expression TEXT, action_type VARCHAR(50) NOT NULL, action_params TEXT, active BOOLEAN NOT NULL DEFAULT TRUE, priority INTEGER DEFAULT 0, created_by BIGINT, created_at TIMESTAMP, updated_at TIMESTAMP,
 active_from TIMESTAMP, active_to TIMESTAMP, is_deleted BOOLEAN NOT NULL DEFAULT FALSE, deleted_at TIMESTAMP, delay_seconds INTEGER DEFAULT 0);
CREATE TABLE IF NOT EXISTS workflow_logs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, rule_id BIGINT, rule_name VARCHAR(100), entity_type VARCHAR(50), entity_id BIGINT, trigger_event VARCHAR(50), action_type VARCHAR(50), status VARCHAR(20),
 input_data TEXT, output_data TEXT, executed_at TIMESTAMP, created_at TIMESTAMP, company_id VARCHAR(36), event_id VARCHAR(120), initiated_by BIGINT, action_params TEXT, available_at TIMESTAMP,
 locked_at TIMESTAMP, attempts INTEGER DEFAULT 0, version BIGINT);
CREATE TABLE IF NOT EXISTS workflow_actions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, company_id VARCHAR(36), name VARCHAR(100) NOT NULL, description VARCHAR(300), type VARCHAR(50) NOT NULL, target_service VARCHAR(100), target_endpoint VARCHAR(200), payload_template TEXT, active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMP);
