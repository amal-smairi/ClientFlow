CREATE TABLE IF NOT EXISTS customers (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, first_name VARCHAR(100) NOT NULL,last_name VARCHAR(100) NOT NULL,
 email VARCHAR(100) UNIQUE,phone VARCHAR(20),company VARCHAR(200),job_title VARCHAR(100),address VARCHAR(300),city VARCHAR(50),state VARCHAR(50),country VARCHAR(50),
 status VARCHAR(20),source VARCHAR(50),company_id VARCHAR(36),website VARCHAR(255),industry VARCHAR(50),annual_revenue DECIMAL(19,2),rating VARCHAR(20),zip_code VARCHAR(20),
 billing_street VARCHAR(200),billing_city VARCHAR(50),billing_state VARCHAR(50),billing_zip_code VARCHAR(20),billing_country VARCHAR(50),
 assigned_to BIGINT,created_at DATETIME(6),is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME(6),created_by BIGINT,updated_at DATETIME(6),
 account_id BIGINT,row_version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS leads (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,first_name VARCHAR(100) NOT NULL,last_name VARCHAR(100) NOT NULL,title VARCHAR(100),email VARCHAR(100),phone VARCHAR(20),company VARCHAR(200),source VARCHAR(50),status VARCHAR(20),score INTEGER,
 is_converted BOOLEAN NOT NULL DEFAULT FALSE,converted_customer_id BIGINT,converted_account_id BIGINT,converted_deal_id BIGINT,
 is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME(6),created_by BIGINT,notes VARCHAR(500),assigned_to BIGINT,company_id VARCHAR(36),website VARCHAR(255),industry VARCHAR(50),annual_revenue DECIMAL(19,2),number_of_employees INTEGER,rating VARCHAR(20),
 street VARCHAR(200),city VARCHAR(100),state VARCHAR(100),zip_code VARCHAR(20),country VARCHAR(100),linkedin_url VARCHAR(255),twitter_handle VARCHAR(255),created_at DATETIME(6),updated_at DATETIME(6),row_version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS activities (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,type VARCHAR(30) NOT NULL,description VARCHAR(300) NOT NULL,customer_id BIGINT,performed_by BIGINT,phone_number VARCHAR(20),lead_id BIGINT,company_id VARCHAR(36),
 is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME(6),created_at DATETIME(6),updated_at DATETIME(6),start_time DATETIME(6),duration INTEGER,outcome VARCHAR(255),direction VARCHAR(255),recording_url VARCHAR(255),
 subject VARCHAR(200),status VARCHAR(20),priority VARCHAR(16),assigned_to BIGINT,created_by BIGINT,end_time DATETIME(6),due_date DATE,reminder_at DATETIME(6),reminder_sent_at DATETIME(6),completed_at DATETIME(6),next_occurrence_id BIGINT,recurrence VARCHAR(16),row_version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS notes (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,content TEXT NOT NULL,customer_id BIGINT,created_by BIGINT,company_id VARCHAR(36),created_at DATETIME(6),updated_at DATETIME(6),
 related_module VARCHAR(32),related_id BIGINT,is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME(6),row_version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS lead_history (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,lead_id BIGINT NOT NULL,field_changed VARCHAR(50) NOT NULL,old_value VARCHAR(500),new_value VARCHAR(500),changed_by BIGINT,company_id VARCHAR(36),changed_at DATETIME(6)
);
CREATE TABLE IF NOT EXISTS accounts (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,name VARCHAR(200) NOT NULL,company_id VARCHAR(36) NOT NULL,website VARCHAR(255),phone VARCHAR(20),industry VARCHAR(100),annual_revenue DECIMAL(19,2),employee_count INTEGER,parent_account_id BIGINT,assigned_to BIGINT,created_by BIGINT,
 billing_address VARCHAR(1000),shipping_address VARCHAR(1000),description VARCHAR(4000),is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME(6),created_at DATETIME(6),updated_at DATETIME(6),row_version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS lead_conversion_jobs (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,lead_id BIGINT NOT NULL,idempotency_key VARCHAR(100) NOT NULL,request_hash VARCHAR(64) NOT NULL,request_json TEXT NOT NULL,owner_id BIGINT NOT NULL,
 account_id BIGINT,contact_id BIGINT,deal_id BIGINT,status VARCHAR(20) NOT NULL,error VARCHAR(500),created_at DATETIME(6),updated_at DATETIME(6),attempted_at DATETIME(6),row_version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uq_conversion_lead UNIQUE(company_id,lead_id),CONSTRAINT uq_conversion_key UNIQUE(company_id,idempotency_key)
);
CREATE TABLE IF NOT EXISTS customer_account_migration_review (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,company_id VARCHAR(36) NOT NULL,customer_id BIGINT NOT NULL,company_name VARCHAR(200),reason VARCHAR(500),
 CONSTRAINT uq_account_review_contact UNIQUE(customer_id)
);
