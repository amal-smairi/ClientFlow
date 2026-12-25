package db.migration;
import org.flywaydb.core.api.migration.*;
import java.sql.*;
import java.util.*;
/** Additive migration: existing business rows and identifiers are retained. */
public class V2__scoped_execution extends BaseJavaMigration {
    public void migrate(Context context) throws Exception { Connection connection=context.getConnection();
        add(connection,"workflow_rules","delay_seconds","INTEGER DEFAULT 0");
        add(connection,"workflow_logs","company_id","VARCHAR(36)");
        add(connection,"workflow_logs","event_id","VARCHAR(120)");
        add(connection,"workflow_logs","initiated_by","BIGINT");
        add(connection,"workflow_logs","action_params","TEXT");
        add(connection,"workflow_logs","available_at","TIMESTAMP");
        add(connection,"workflow_logs","locked_at","TIMESTAMP");
        add(connection,"workflow_logs","attempts","INTEGER DEFAULT 0");
        add(connection,"workflow_logs","version","BIGINT");
        add(connection,"workflow_actions","company_id","VARCHAR(36)");
        try(Statement statement=connection.createStatement()) { statement.executeUpdate("UPDATE workflow_logs SET company_id=(SELECT company_id FROM workflow_rules WHERE workflow_rules.id=workflow_logs.rule_id) WHERE company_id IS NULL"); }
        try(Statement statement=connection.createStatement()){statement.executeUpdate("UPDATE workflow_logs SET version=0 WHERE version IS NULL");}
        index(connection,"workflow_logs","uq_workflow_event_rule","CREATE UNIQUE INDEX uq_workflow_event_rule ON workflow_logs(company_id,event_id,rule_id)");
        index(connection,"workflow_logs","idx_workflow_due","CREATE INDEX idx_workflow_due ON workflow_logs(status,available_at)");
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
