package db.migration;
import org.flywaydb.core.api.migration.*;
import java.sql.*;
import java.util.Locale;
/** Adds columns to legacy Hibernate-managed databases without replacing any records. */
public class V2__versioned_records extends BaseJavaMigration {
 @Override public void migrate(Context context)throws SQLException{
  Connection connection=context.getConnection();
        add(connection,"campaigns","version","BIGINT NOT NULL DEFAULT 0");
  try(Statement statement=connection.createStatement()){statement.executeUpdate("UPDATE campaigns SET version=0 WHERE version IS NULL");}

 }
 private void add(Connection c,String table,String column,String ddl)throws SQLException{
  boolean exists=false;try(ResultSet columns=c.getMetaData().getColumns(c.getCatalog(),null,null,null)){while(columns.next())if(table.equals(columns.getString("TABLE_NAME").toLowerCase(Locale.ROOT))&&column.equals(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT))){exists=true;break;}}
  if(!exists)try(Statement statement=c.createStatement()){statement.execute("ALTER TABLE "+table+" ADD COLUMN "+column+" "+ddl);}
 }
}
