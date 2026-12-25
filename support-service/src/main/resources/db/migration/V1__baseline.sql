CREATE TABLE IF NOT EXISTS tickets (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,subject VARCHAR(200) NOT NULL,description TEXT,status VARCHAR(20),priority VARCHAR(20),category VARCHAR(50),customer_id BIGINT,assigned_to BIGINT,created_by BIGINT,company_id VARCHAR(36),
 created_at DATETIME,updated_at DATETIME,resolved_at DATETIME,sla_deadline DATETIME,resolution_time BIGINT,first_response_time DATETIME,first_response_deadline DATETIME,
 is_deleted BOOLEAN NOT NULL DEFAULT FALSE,deleted_at DATETIME,version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS ticket_responses (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,message TEXT NOT NULL,responded_by BIGINT,responder_type VARCHAR(20),company_id VARCHAR(36),ticket_id BIGINT,created_at DATETIME,
 CONSTRAINT fk_ticket_response FOREIGN KEY(ticket_id) REFERENCES tickets(id)
);
