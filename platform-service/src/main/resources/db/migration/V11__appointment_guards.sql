CREATE TABLE appointment_guards (
 company_id VARCHAR(36) NOT NULL,
 host_id BIGINT NOT NULL,
 PRIMARY KEY(company_id,host_id)
);
