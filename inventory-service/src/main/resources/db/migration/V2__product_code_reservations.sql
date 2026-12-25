CREATE TABLE inventory_product_codes (
 company_id VARCHAR(36) NOT NULL,
 code VARCHAR(100) NOT NULL,
 product_id BIGINT NOT NULL,
 PRIMARY KEY(company_id,code),
 CONSTRAINT uq_inventory_code_record UNIQUE(product_id)
);
