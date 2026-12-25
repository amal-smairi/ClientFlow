CREATE TABLE record_tags (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 company_id VARCHAR(36) NOT NULL,
 module_key VARCHAR(64) NOT NULL,
 name VARCHAR(64) NOT NULL,
 color VARCHAR(7) NOT NULL,
 created_by BIGINT NOT NULL,
 CONSTRAINT uq_tag_name UNIQUE(company_id,module_key,name)
);
CREATE TABLE record_tag_links (
 company_id VARCHAR(36) NOT NULL,
 module_key VARCHAR(64) NOT NULL,
 record_id BIGINT NOT NULL,
 tag_id BIGINT NOT NULL,
 PRIMARY KEY(company_id,module_key,record_id,tag_id),
 CONSTRAINT fk_record_tag FOREIGN KEY(tag_id) REFERENCES record_tags(id)
);
