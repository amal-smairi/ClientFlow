package db.migration;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
/** Additive migration for databases originally created by Hibernate ddl-auto:update. */
public class V2__identity_session_versions extends BaseJavaMigration {
    @Override public void migrate(Context context) throws Exception {
        Connection connection=context.getConnection();
        if(!hasColumn(connection,"token_version")) {
            try(Statement statement=connection.createStatement()) {
                statement.execute("ALTER TABLE users ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0");
            }
        }
        if(!hasColumn(connection,"row_version")) {
            try(Statement statement=connection.createStatement()) {
                statement.execute("ALTER TABLE users ADD COLUMN row_version BIGINT NOT NULL DEFAULT 0");
            }
        }
    }
    private boolean hasColumn(Connection connection,String name) throws Exception {
        try(ResultSet columns=connection.getMetaData().getColumns(connection.getCatalog(),null,null,null)) {
            while(columns.next()) {
                if("users".equalsIgnoreCase(columns.getString("TABLE_NAME"))
                    &&name.equalsIgnoreCase(columns.getString("COLUMN_NAME")))return true;
            }
        }
        return false;
    }
}
