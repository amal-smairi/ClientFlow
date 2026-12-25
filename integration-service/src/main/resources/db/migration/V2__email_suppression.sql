CREATE TABLE email_suppressions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,email VARCHAR(254) NOT NULL,reason VARCHAR(100) NOT NULL,created_by BIGINT,created_at DATETIME,
 CONSTRAINT uq_email_suppression UNIQUE(company_id,email)
);
