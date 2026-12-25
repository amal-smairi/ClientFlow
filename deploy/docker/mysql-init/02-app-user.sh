#!/bin/sh
set -eu

case "${CRM_APP_DB_USER:-}" in
  ""|*[!A-Za-z0-9_]*) echo "CRM_APP_DB_USER may contain only letters, digits, and underscores." >&2; exit 1 ;;
esac
case "${CRM_APP_DB_PASSWORD:-}" in
  ""|*[!A-Za-z0-9_-]*) echo "CRM_APP_DB_PASSWORD may contain only letters, digits, underscores, and hyphens." >&2; exit 1 ;;
esac

mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE USER IF NOT EXISTS '${CRM_APP_DB_USER}'@'%' IDENTIFIED BY '${CRM_APP_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON auth_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON customer_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON sales_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON marketing_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON support_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON analytics_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON workflow_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON integration_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON notification_db.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON crm_platform.* TO '${CRM_APP_DB_USER}'@'%';
GRANT ALL PRIVILEGES ON crm_inventory.* TO '${CRM_APP_DB_USER}'@'%';
FLUSH PRIVILEGES;
SQL
