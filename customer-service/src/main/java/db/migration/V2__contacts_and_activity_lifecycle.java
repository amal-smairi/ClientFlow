package db.migration;
import java.sql.*;
import java.util.*;
import org.flywaydb.core.api.migration.*;
public class V2__contacts_and_activity_lifecycle extends BaseJavaMigration {
 @Override public void migrate(Context context)throws Exception {
  Connection c=context.getConnection();
  add(c,"customers","account_id","BIGINT");add(c,"customers","row_version","BIGINT NOT NULL DEFAULT 0");
  add(c,"leads","converted_account_id","BIGINT");add(c,"leads","converted_deal_id","BIGINT");add(c,"leads","row_version","BIGINT NOT NULL DEFAULT 0");
  String[][] fields={{"subject","VARCHAR(200)"},{"status","VARCHAR(20)"},{"priority","VARCHAR(16)"},{"assigned_to","BIGINT"},{"created_by","BIGINT"},{"end_time","DATETIME(6)"},{"due_date","DATE"},{"reminder_at","DATETIME(6)"},{"reminder_sent_at","DATETIME(6)"},{"completed_at","DATETIME(6)"},{"next_occurrence_id","BIGINT"},{"recurrence","VARCHAR(16)"},{"row_version","BIGINT NOT NULL DEFAULT 0"}};
  for(String[] field:fields)add(c,"activities",field[0],field[1]);
  add(c,"notes","related_module","VARCHAR(32)");add(c,"notes","related_id","BIGINT");add(c,"notes","is_deleted","BOOLEAN NOT NULL DEFAULT FALSE");add(c,"notes","deleted_at","DATETIME(6)");add(c,"notes","row_version","BIGINT NOT NULL DEFAULT 0");
  try(Statement sql=c.createStatement()) {
   sql.executeUpdate("UPDATE activities SET subject=SUBSTRING(COALESCE(NULLIF(description,''),'Activity'),1,200) WHERE subject IS NULL");
   sql.executeUpdate("UPDATE activities SET status='COMPLETED' WHERE status IS NULL AND type IN ('CALL','EMAIL','NOTE')");
   sql.executeUpdate("UPDATE activities SET status='NOT_STARTED' WHERE status IS NULL");
   sql.executeUpdate("UPDATE activities SET priority='NORMAL' WHERE priority IS NULL");
   sql.executeUpdate("UPDATE activities SET recurrence='NONE' WHERE recurrence IS NULL");
   sql.executeUpdate("UPDATE activities SET assigned_to=performed_by WHERE assigned_to IS NULL");
   sql.executeUpdate("UPDATE notes SET related_module='contacts',related_id=customer_id WHERE related_module IS NULL AND customer_id IS NOT NULL");
  }
  migrateAccounts(c);
 }
 private void migrateAccounts(Connection c)throws Exception {
  Map<String,List<Map<String,Object>>> groups=new LinkedHashMap<>();
  try(Statement sql=c.createStatement();ResultSet rows=sql.executeQuery("SELECT id,company_id,company,assigned_to,created_by,website,phone,industry,annual_revenue FROM customers WHERE account_id IS NULL AND company IS NOT NULL AND company_id IS NOT NULL")) {
   while(rows.next()) {
    String name=rows.getString("company").trim();if(name.isEmpty())continue;
    Map<String,Object> row=new LinkedHashMap<>();for(String column:new String[]{"id","company_id","assigned_to","created_by","website","phone","industry","annual_revenue"})row.put(column,rows.getObject(column));row.put("name",name);
    String key=rows.getString("company_id")+"|"+name.toLowerCase(Locale.ROOT);groups.computeIfAbsent(key,k->new ArrayList<>()).add(row);
   }
  }
  for(List<Map<String,Object>> group:groups.values()) {
   Set<String> names=new HashSet<>();group.forEach(row->names.add(row.get("name").toString()));
   if(names.size()>1) {
    for(Map<String,Object> row:group)try(PreparedStatement insert=c.prepareStatement("INSERT INTO customer_account_migration_review(company_id,customer_id,company_name,reason) VALUES(?,?,?,?)")) {
     insert.setObject(1,row.get("company_id"));insert.setObject(2,row.get("id"));insert.setObject(3,row.get("name"));insert.setString(4,"Company names differ only by case. Choose an account explicitly; contacts were not merged.");insert.executeUpdate();
    }continue;
   }
   Map<String,Object> first=group.get(0);Long accountId;
   try(PreparedStatement insert=c.prepareStatement("INSERT INTO accounts(name,company_id,website,phone,industry,annual_revenue,assigned_to,created_by,is_deleted,created_at,updated_at,row_version) VALUES(?,?,?,?,?,?,?,?,FALSE,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0)",Statement.RETURN_GENERATED_KEYS)) {
    String[] keys={"name","company_id","website","phone","industry","annual_revenue","assigned_to","created_by"};for(int i=0;i<keys.length;i++)insert.setObject(i+1,first.get(keys[i]));insert.executeUpdate();
    try(ResultSet generated=insert.getGeneratedKeys()){if(!generated.next())throw new SQLException("Account ID was not generated");accountId=generated.getLong(1);}
   }
   for(Map<String,Object> row:group)try(PreparedStatement update=c.prepareStatement("UPDATE customers SET account_id=? WHERE id=? AND company_id=?")) {
    update.setLong(1,accountId);update.setObject(2,row.get("id"));update.setObject(3,row.get("company_id"));update.executeUpdate();
   }
  }
 }
 private void add(Connection c,String table,String column,String type)throws Exception {
  boolean exists=false;try(ResultSet fields=c.getMetaData().getColumns(c.getCatalog(),null,null,null)) {
   while(fields.next())if(table.equalsIgnoreCase(fields.getString("TABLE_NAME"))&&column.equalsIgnoreCase(fields.getString("COLUMN_NAME"))){exists=true;break;}
  }
  if(!exists)try(Statement sql=c.createStatement()){sql.execute("ALTER TABLE "+table+" ADD COLUMN "+column+" "+type);}
 }
}
