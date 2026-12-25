package db.migration;
import org.flywaydb.core.api.migration.*;
import java.sql.*;
import java.util.Locale;
/** Adds columns to legacy Hibernate-managed databases without replacing any records. */
public class V2__versioned_records extends BaseJavaMigration {
 @Override public void migrate(Context context)throws SQLException{
  Connection connection=context.getConnection();
        add(connection,"tickets","version","BIGINT NOT NULL DEFAULT 0");
        add(connection,"tickets","first_response_deadline","DATETIME");
  try(Statement statement=connection.createStatement()){statement.executeUpdate("UPDATE tickets SET version=0 WHERE version IS NULL");}
  try(Statement statement=connection.createStatement()){statement.executeUpdate("UPDATE ticket_responses SET company_id=(SELECT company_id FROM tickets WHERE tickets.id=ticket_responses.ticket_id) WHERE company_id IS NULL AND ticket_id IS NOT NULL");}

 }
 private void add(Connection c,String table,String column,String ddl)throws SQLException{
  boolean exists=false;try(ResultSet columns=c.getMetaData().getColumns(c.getCatalog(),null,null,null)){while(columns.next())if(table.equals(columns.getString("TABLE_NAME").toLowerCase(Locale.ROOT))&&column.equals(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT))){exists=true;break;}}
  if(!exists)try(Statement statement=c.createStatement()){statement.execute("ALTER TABLE "+table+" ADD COLUMN "+column+" "+ddl);}
 }
}
