CREATE TABLE home_preferences (
 company_id VARCHAR(36) NOT NULL,
 user_id BIGINT NOT NULL,
 selected_view VARCHAR(16) NOT NULL,
 components_json LONGTEXT NOT NULL,
 setup_collapsed BOOLEAN NOT NULL,
 active_setup_step VARCHAR(32) NOT NULL,
 version BIGINT NOT NULL,
 PRIMARY KEY (company_id, user_id)
);
