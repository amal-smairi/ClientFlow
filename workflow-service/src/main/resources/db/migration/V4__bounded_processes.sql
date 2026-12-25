CREATE TABLE process_definitions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,name VARCHAR(200) NOT NULL,kind VARCHAR(20) NOT NULL,module_key VARCHAR(30) NOT NULL,definition LONGTEXT NOT NULL,status VARCHAR(20) NOT NULL,published_version INTEGER NOT NULL DEFAULT 0,created_by BIGINT,deleted BOOLEAN NOT NULL DEFAULT FALSE,created_at DATETIME,updated_at DATETIME,version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX idx_process_definition_scope ON process_definitions(company_id,kind,status,deleted);
CREATE TABLE process_versions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,definition_id BIGINT NOT NULL,version_number INTEGER NOT NULL,definition LONGTEXT NOT NULL,published_by BIGINT,created_at DATETIME,
 CONSTRAINT uq_process_version UNIQUE(definition_id,version_number),CONSTRAINT fk_process_version_definition FOREIGN KEY(definition_id) REFERENCES process_definitions(id)
);
CREATE TABLE process_instances (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,definition_id BIGINT NOT NULL,published_version INTEGER NOT NULL,kind VARCHAR(20) NOT NULL,module_key VARCHAR(30) NOT NULL,record_id BIGINT NOT NULL,created_by BIGINT NOT NULL,idempotency_key VARCHAR(120) NOT NULL,context_json LONGTEXT NOT NULL,status VARCHAR(32) NOT NULL,state VARCHAR(64),current_stage INTEGER NOT NULL DEFAULT 0,sequence INTEGER NOT NULL DEFAULT 0,error VARCHAR(500),created_at DATETIME,updated_at DATETIME,version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_process_instance_key UNIQUE(company_id,definition_id,idempotency_key),CONSTRAINT fk_process_instance_definition FOREIGN KEY(definition_id) REFERENCES process_definitions(id)
);
CREATE INDEX idx_process_instance_scope ON process_instances(company_id,created_by,kind,status);
CREATE TABLE process_participants (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,instance_id BIGINT NOT NULL,user_id BIGINT NOT NULL,created_at DATETIME,
 CONSTRAINT uq_process_participant UNIQUE(instance_id,user_id),CONSTRAINT fk_process_participant_instance FOREIGN KEY(instance_id) REFERENCES process_instances(id)
);
CREATE TABLE process_jobs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,instance_id BIGINT NOT NULL,sequence INTEGER NOT NULL,step_index INTEGER NOT NULL,step_key VARCHAR(64) NOT NULL,action_type VARCHAR(30) NOT NULL,params_json LONGTEXT NOT NULL,condition_json TEXT,status VARCHAR(30) NOT NULL,delay_seconds INTEGER NOT NULL DEFAULT 0,attempts INTEGER NOT NULL DEFAULT 0,available_at DATETIME,created_at DATETIME,updated_at DATETIME,output VARCHAR(500),version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_process_job_step UNIQUE(instance_id,sequence,step_index),CONSTRAINT fk_process_job_instance FOREIGN KEY(instance_id) REFERENCES process_instances(id)
);
CREATE INDEX idx_process_job_due ON process_jobs(status,available_at);
CREATE TABLE process_decisions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,instance_id BIGINT NOT NULL,stage_key VARCHAR(64) NOT NULL,user_id BIGINT NOT NULL,decision VARCHAR(20) NOT NULL,comment VARCHAR(1000),created_at DATETIME,
 CONSTRAINT uq_process_decision UNIQUE(instance_id,stage_key,user_id),CONSTRAINT fk_process_decision_instance FOREIGN KEY(instance_id) REFERENCES process_instances(id)
);
CREATE TABLE process_events (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,definition_id BIGINT,instance_id BIGINT,actor_user_id BIGINT,action VARCHAR(40) NOT NULL,message VARCHAR(500),created_at DATETIME
);
CREATE INDEX idx_process_event_scope ON process_events(company_id,instance_id,created_at);
