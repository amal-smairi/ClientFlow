CREATE TABLE IF NOT EXISTS report_schedule_guard(id INTEGER PRIMARY KEY);
INSERT INTO report_schedule_guard(id) SELECT 1 WHERE NOT EXISTS(SELECT id FROM report_schedule_guard WHERE id=1);
CREATE TABLE IF NOT EXISTS report_schedules (
 id VARCHAR(36) PRIMARY KEY,company_id VARCHAR(36) NOT NULL,owner_id BIGINT NOT NULL,report_id BIGINT NOT NULL,name VARCHAR(160) NOT NULL,
 frequency VARCHAR(10) NOT NULL,zone_id VARCHAR(80) NOT NULL,local_time VARCHAR(8) NOT NULL,day_of_week INTEGER,
 enabled BOOLEAN NOT NULL,cancelled BOOLEAN NOT NULL DEFAULT FALSE,next_run_at DATETIME(6),row_version BIGINT NOT NULL DEFAULT 0,
 created_at DATETIME(6) NOT NULL,updated_at DATETIME(6) NOT NULL
);
CREATE INDEX idx_report_schedule_due ON report_schedules(enabled,cancelled,next_run_at);
CREATE INDEX idx_report_schedule_company ON report_schedules(company_id,created_at);
CREATE TABLE IF NOT EXISTS scheduled_report_runs (
 id VARCHAR(36) PRIMARY KEY,company_id VARCHAR(36) NOT NULL,schedule_id VARCHAR(36) NOT NULL,report_id BIGINT NOT NULL,owner_id BIGINT NOT NULL,
 request_key VARCHAR(128),status VARCHAR(24) NOT NULL,scheduled_for DATETIME(6) NOT NULL,available_at DATETIME(6) NOT NULL,
 attempts INTEGER NOT NULL DEFAULT 0,cancel_requested BOOLEAN NOT NULL DEFAULT FALSE,lease_token VARCHAR(36),claimed_at DATETIME(6),
 error_code VARCHAR(64),error_message VARCHAR(300),file_name VARCHAR(100),export_row_count BIGINT,source_record_count BIGINT,byte_count BIGINT,sha256 VARCHAR(64),
 created_at DATETIME(6) NOT NULL,finished_at DATETIME(6),
 CONSTRAINT uq_scheduled_report_request UNIQUE(company_id,owner_id,request_key),
 CONSTRAINT fk_scheduled_report_schedule FOREIGN KEY(schedule_id) REFERENCES report_schedules(id)
);
CREATE INDEX idx_scheduled_report_due ON scheduled_report_runs(status,available_at,claimed_at);
CREATE INDEX idx_scheduled_report_company ON scheduled_report_runs(company_id,schedule_id,created_at);
