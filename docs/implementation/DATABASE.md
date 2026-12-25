# Database migration and recovery

Stop application writers before a coordinated backup or migration. A
single-transaction dump is consistent within a schema, not across independently
changing service databases. Keep signing/encryption configuration protected and
separate from SQL backups.

Before attaching existing data, establish whether legacy naive timestamps were
written as UTC or local company time. The new services use the documented
[UTC wall-clock contract](../../crm-common/UTC_DATA_SOURCE.md). Migrations do not
silently shift historical values; review their interpretation on the restored
copy before deploying against the original databases.

Create a private MySQL client configuration (permission `600`) outside source
control, with host, port, user, password and protocol. Credentials are read from
that file and never passed as command arguments.

```sh
python3 tools/database_snapshot.py backup \
  --defaults-file /absolute/private/mysql-client.cnf \
  --directory /absolute/private/backup-before-migration \
  --schemas auth_db customer_db sales_db marketing_db support_db analytics_db \
    workflow_db integration_db notification_db crm_platform crm_inventory
```

Pass only existing schemas. The tool writes compressed dumps, SHA-256 checksums
and per-table row counts. An incomplete backup has no complete manifest.

Restoration creates new schemas and refuses to overwrite an existing target:

```sh
python3 tools/database_snapshot.py restore \
  --defaults-file /absolute/private/isolated-mysql-client.cnf \
  --directory /absolute/private/backup-before-migration \
  --target-prefix uniq_restore_trial
```

Restored row counts must reconcile. Qualified schema identifiers are rewritten
while quoted business values are preserved. Custom stored programs require
manual review; this application's migrations do not create them. Restored
schemas are not attached to services automatically.

The snapshot CLI covers SQL data. Attachments under `CRM_DOCUMENT_ROOT` and CSV
files under `CRM_REPORT_EXPORT_ROOT` need a coordinated backup of their private
persistent volumes while writers are stopped. Restore those files alongside the
database references and preserve the configured encryption keys separately.
Check attachment bytes and scheduled-export SHA-256 receipts on the restored
copy. SQL row-count reconciliation alone does not verify file recovery.

Flyway migrations are additive and versioned. Do not re-enable Hibernate
`ddl-auto=update` or baseline an arbitrary version. Resolve unexpected migration
errors on a restored copy first. The acceptance runner uses separate
`uniq_acceptance_*` schemas on port13306 and never drops normal schemas.
