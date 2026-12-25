package db.migration;
import org.flywaydb.core.api.migration.*;
import java.sql.*;
import java.util.Locale;
/** Adds columns to legacy Hibernate-managed databases without replacing any records. */
public class V2__versioned_records extends BaseJavaMigration {
 @Override public void migrate(Context context)throws SQLException{
  Connection connection=context.getConnection();
        add(connection,"reports","version","BIGINT NOT NULL DEFAULT 0");
        add(connection,"reports","updated_at","DATETIME");
        add(connection,"reports","is_deleted","BOOLEAN NOT NULL DEFAULT FALSE");
        add(connection,"reports","deleted_at","DATETIME");
  try(Statement statement=connection.createStatement()){statement.executeUpdate("UPDATE reports SET version=0 WHERE version IS NULL");}
  try(Statement statement=connection.createStatement()){statement.executeUpdate("UPDATE reports SET updated_at=created_at WHERE updated_at IS NULL");}
  boolean jsonColumn=false;try(ResultSet columns=connection.getMetaData().getColumns(connection.getCatalog(),null,null,null)){while(columns.next())if("reports".equalsIgnoreCase(columns.getString("TABLE_NAME"))&&"data".equalsIgnoreCase(columns.getString("COLUMN_NAME"))&&"JSON".equalsIgnoreCase(columns.getString("TYPE_NAME")))jsonColumn=true;}
  if(jsonColumn)try(Statement statement=connection.createStatement()){statement.execute("ALTER TABLE reports MODIFY COLUMN data LONGTEXT");}

 }
 private void add(Connection c,String table,String column,String ddl)throws SQLException{
  boolean exists=false;try(ResultSet columns=c.getMetaData().getColumns(c.getCatalog(),null,null,null)){while(columns.next())if(table.equals(columns.getString("TABLE_NAME").toLowerCase(Locale.ROOT))&&column.equals(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT))){exists=true;break;}}
  if(!exists)try(Statement statement=c.createStatement()){statement.execute("ALTER TABLE "+table+" ADD COLUMN "+column+" "+ddl);}
 }
}
