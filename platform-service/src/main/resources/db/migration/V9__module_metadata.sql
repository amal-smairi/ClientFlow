CREATE TABLE crm_module_metadata (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,module_key VARCHAR(64) NOT NULL,label VARCHAR(200) NOT NULL,module_group VARCHAR(40) NOT NULL,permission VARCHAR(30) NOT NULL,core_overlay BOOLEAN NOT NULL DEFAULT FALSE,status VARCHAR(20) NOT NULL,draft_json LONGTEXT NOT NULL,published_json LONGTEXT,published_version INTEGER NOT NULL DEFAULT 0,created_by BIGINT,published_by BIGINT,created_at DATETIME,updated_at DATETIME,version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_module_metadata_scope UNIQUE(company_id,module_key)
);
CREATE INDEX idx_module_metadata_published ON crm_module_metadata(company_id,status,core_overlay);
CREATE TABLE crm_module_metadata_versions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,metadata_id BIGINT NOT NULL,module_key VARCHAR(64) NOT NULL,version_number INTEGER NOT NULL,schema_json LONGTEXT NOT NULL,published_by BIGINT,created_at DATETIME,
 CONSTRAINT uq_module_metadata_version UNIQUE(company_id,module_key,version_number),CONSTRAINT fk_module_metadata_version FOREIGN KEY(metadata_id) REFERENCES crm_module_metadata(id)
);
