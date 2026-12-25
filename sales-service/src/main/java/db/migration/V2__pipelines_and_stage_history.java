package db.migration;
import java.sql.*;
import java.util.*;
import org.flywaydb.core.api.migration.*;
public class V2__pipelines_and_stage_history extends BaseJavaMigration {
 @Override public void migrate(Context context)throws Exception {
  Connection c=context.getConnection();add(c,"deals","pipeline_id","BIGINT");add(c,"deals","account_id","BIGINT");add(c,"deals","currency","VARCHAR(3)");add(c,"deals","closed_at","DATETIME(6)");add(c,"deals","row_version","BIGINT NOT NULL DEFAULT 0");
  for(String table:Arrays.asList("opportunities","followups")){add(c,table,"is_deleted","BOOLEAN NOT NULL DEFAULT FALSE");add(c,table,"deleted_at","DATETIME(6)");}
  try(Statement s=c.createStatement()){s.executeUpdate("UPDATE deals SET currency='INR' WHERE currency IS NULL");s.executeUpdate("UPDATE deals SET closed_at=COALESCE(updated_at,created_at,CURRENT_TIMESTAMP) WHERE closed_at IS NULL AND stage IN ('CLOSED_WON','CLOSED_LOST')");}
  Map<String,Long> pipelines=new HashMap<>();
  try(Statement s=c.createStatement();ResultSet rows=s.executeQuery("SELECT id,company_id,pipeline_name,stage FROM deals WHERE pipeline_id IS NULL AND company_id IS NOT NULL")) {
   List<Object[]> pending=new ArrayList<>();while(rows.next())pending.add(new Object[]{rows.getLong(1),rows.getString(2),rows.getString(3),rows.getString(4)});
   for(Object[] row:pending){String name=row[2]==null||row[2].toString().trim().isEmpty()?"Standard":row[2].toString().trim();String key=row[1]+"|"+name;Long pipeline=pipelines.get(key);
    if(pipeline==null){try(PreparedStatement insert=c.prepareStatement("INSERT INTO pipelines(company_id,name,created_at,row_version) VALUES(?,?,CURRENT_TIMESTAMP,0)",Statement.RETURN_GENERATED_KEYS)){insert.setObject(1,row[1]);insert.setString(2,name);insert.executeUpdate();try(ResultSet ids=insert.getGeneratedKeys()){if(!ids.next())throw new SQLException("Missing pipeline ID");pipeline=ids.getLong(1);}}pipelines.put(key,pipeline);stages(c,pipeline);}
    try(PreparedStatement update=c.prepareStatement("UPDATE deals SET pipeline_id=?,probability=COALESCE(probability,?) WHERE id=?")){update.setLong(1,pipeline);update.setInt(2,probability(Objects.toString(row[3],"NEW")));update.setObject(3,row[0]);update.executeUpdate();}
    try(PreparedStatement history=c.prepareStatement("INSERT INTO deal_stage_history(deal_id,pipeline_id,company_id,to_stage,changed_by,changed_at,value,probability,currency) SELECT id,pipeline_id,company_id,stage,created_by,COALESCE(updated_at,created_at,CURRENT_TIMESTAMP),value,probability,currency FROM deals WHERE id=?")){history.setObject(1,row[0]);history.executeUpdate();}
   }
  }
 }
 private int probability(String code){switch(code){case"QUALIFIED":return 25;case"PROPOSAL":return 50;case"NEGOTIATION":return 75;case"CLOSED_WON":return 100;case"CLOSED_LOST":return 0;default:return 10;}}
 private void stages(Connection c,long id)throws SQLException {String[] codes={"NEW","QUALIFIED","PROPOSAL","NEGOTIATION","CLOSED_WON","CLOSED_LOST"};for(int i=0;i<codes.length;i++)try(PreparedStatement s=c.prepareStatement("INSERT INTO pipeline_stages(pipeline_id,code,label,probability,closed,won,position) VALUES(?,?,?,?,?,?,?)")){s.setLong(1,id);s.setString(2,codes[i]);s.setString(3,codes[i].replace('_',' '));s.setInt(4,probability(codes[i]));s.setBoolean(5,i>=4);s.setBoolean(6,i==4);s.setInt(7,i);s.executeUpdate();}}
 private void add(Connection c,String table,String column,String type)throws Exception {boolean exists=false;try(ResultSet fields=c.getMetaData().getColumns(c.getCatalog(),null,null,null)){while(fields.next())if(table.equalsIgnoreCase(fields.getString("TABLE_NAME"))&&column.equalsIgnoreCase(fields.getString("COLUMN_NAME"))){exists=true;break;}}if(!exists)try(Statement s=c.createStatement()){s.execute("ALTER TABLE "+table+" ADD COLUMN "+column+" "+type);}}
}
