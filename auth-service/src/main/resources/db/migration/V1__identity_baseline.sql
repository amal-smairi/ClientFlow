CREATE TABLE IF NOT EXISTS roles (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(30) NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS permissions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(200)
);
CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(50) NOT NULL UNIQUE,
  email VARCHAR(100) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,
  full_name VARCHAR(100), phone VARCHAR(20), company_name VARCHAR(150), company_id VARCHAR(36),
  enabled BOOLEAN NOT NULL DEFAULT TRUE, last_login_at DATETIME(6),
  is_deleted BOOLEAN NOT NULL DEFAULT FALSE, deleted_at DATETIME(6),
  created_at DATETIME(6), updated_at DATETIME(6), created_by BIGINT,
  token_version BIGINT NOT NULL DEFAULT 0,
  row_version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS user_roles (
  user_id BIGINT NOT NULL, role_id BIGINT NOT NULL,
  PRIMARY KEY(user_id,role_id),
  FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(role_id) REFERENCES roles(id)
);
CREATE TABLE IF NOT EXISTS role_permissions (
  role_id BIGINT NOT NULL, permission_id BIGINT NOT NULL,
  PRIMARY KEY(role_id,permission_id),
  FOREIGN KEY(role_id) REFERENCES roles(id), FOREIGN KEY(permission_id) REFERENCES permissions(id)
);
CREATE TABLE IF NOT EXISTS user_permissions (
  user_id BIGINT NOT NULL, permission_id BIGINT NOT NULL,
  PRIMARY KEY(user_id,permission_id),
  FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(permission_id) REFERENCES permissions(id)
);
CREATE TABLE IF NOT EXISTS auth_bootstrap_guard (id INTEGER PRIMARY KEY);
INSERT INTO auth_bootstrap_guard (id) SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM auth_bootstrap_guard WHERE id=1);
CREATE TABLE IF NOT EXISTS auth_recovery_tokens (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, token_hash VARCHAR(64) NOT NULL UNIQUE,
  user_id BIGINT NOT NULL, purpose VARCHAR(16) NOT NULL,
  created_at DATETIME(6) NOT NULL, expires_at DATETIME(6) NOT NULL, used_at DATETIME(6),
  FOREIGN KEY(user_id) REFERENCES users(id)
);
CREATE TABLE IF NOT EXISTS auth_mail_outbox (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, recipient VARCHAR(100) NOT NULL, company_id VARCHAR(36) NOT NULL,
  encrypted_payload TEXT NOT NULL, status VARCHAR(16) NOT NULL,
  attempts INTEGER NOT NULL, created_at DATETIME(6) NOT NULL, next_attempt_at DATETIME(6) NOT NULL,
  expires_at DATETIME(6) NOT NULL, sent_at DATETIME(6), error_message VARCHAR(200)
);
