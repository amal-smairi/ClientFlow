CREATE TABLE IF NOT EXISTS campaigns (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(200) NOT NULL,description VARCHAR(500),type VARCHAR(20),status VARCHAR(20),company_id VARCHAR(36),
 start_date DATETIME,end_date DATETIME,budget DOUBLE,goal VARCHAR(255),target_audience INTEGER,sent_count INTEGER,open_count INTEGER,click_count INTEGER,conversion_count INTEGER,bounce_rate DOUBLE,
 is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME,created_by BIGINT,created_at DATETIME,updated_at DATETIME,version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS email_templates (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(200) NOT NULL,subject VARCHAR(200) NOT NULL,body TEXT,company_id VARCHAR(36),category VARCHAR(50),active BOOLEAN NOT NULL DEFAULT TRUE,created_by BIGINT,created_at DATETIME
);
CREATE TABLE IF NOT EXISTS segments (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(100) NOT NULL,description VARCHAR(300),criteria VARCHAR(500),company_id VARCHAR(36),member_count INTEGER,created_by BIGINT,created_at DATETIME
);
