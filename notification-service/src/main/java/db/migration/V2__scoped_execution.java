package db.migration;
import org.flywaydb.core.api.migration.*;
import java.sql.*;
import java.util.*;
/** Additive migration: existing business rows and identifiers are retained. */
public class V2__scoped_execution extends BaseJavaMigration {
    public void migrate(Context context) throws Exception { Connection connection=context.getConnection();
        add(connection,"notifications","company_id","VARCHAR(36)");
        add(connection,"notifications","idempotency_key","VARCHAR(190)");
        add(connection,"notifications","created_by","BIGINT");
        add(connection,"notifications","delivery_id","BIGINT");
        add(connection,"notifications","version","BIGINT");
        try(Statement statement=connection.createStatement()){statement.executeUpdate("UPDATE notifications SET version=0 WHERE version IS NULL");}
        index(connection,"notifications","uq_notification_company_key","CREATE UNIQUE INDEX uq_notification_company_key ON notifications(company_id,idempotency_key)");
    }
    private void add(Connection c,String table,String column,String definition) throws SQLException {
        boolean exists=false;
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT * FROM "+table+" WHERE 1=0")) { ResultSetMetaData meta=r.getMetaData(); for(int i=1;i<=meta.getColumnCount();i++) if(column.equalsIgnoreCase(meta.getColumnName(i))) exists=true; }
        if(!exists) try(Statement s=c.createStatement()) { s.executeUpdate("ALTER TABLE "+table+" ADD COLUMN "+column+" "+definition); }
    }
    private void index(Connection c,String table,String name,String sql) throws SQLException {
        String actual=table;
        try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT * FROM "+table+" WHERE 1=0")) { actual=r.getMetaData().getTableName(1); }
        boolean exists=false;try(ResultSet indexes=c.getMetaData().getIndexInfo(c.getCatalog(),null,actual,false,false)) {while(indexes.next())if(name.equalsIgnoreCase(indexes.getString("INDEX_NAME")))exists=true;}
        if(!exists)try(Statement s=c.createStatement()){s.executeUpdate(sql);}
    }
}
