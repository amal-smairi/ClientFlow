CREATE TABLE ai_request_guard (id INTEGER PRIMARY KEY);
INSERT INTO ai_request_guard(id) VALUES(1);
CREATE INDEX idx_ai_receipt_company_time ON ai_request_receipts(company_id,created_at);
