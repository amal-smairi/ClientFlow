package db.common;
import com.fasterxml.jackson.databind.*;
import org.flywaydb.core.api.migration.*;
import java.sql.*;import java.util.*;
/** Keep the complete source value; an index prefix must never truncate data. */
public class V14__full_field_text extends BaseJavaMigration {
 @Override public void migrate(Context context)throws Exception{
  Connection connection=context.getConnection();boolean mysql=connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT).contains("mysql");boolean found=false;
  try(ResultSet indexes=connection.getMetaData().getIndexInfo(null,null,"crm_record_fields",false,false)){while(indexes.next())if("idx_record_field_search".equalsIgnoreCase(indexes.getString("INDEX_NAME")))found=true;}
  if(!found&&!mysql)try(ResultSet indexes=connection.getMetaData().getIndexInfo(null,null,"CRM_RECORD_FIELDS",false,false)){while(indexes.next())if("idx_record_field_search".equalsIgnoreCase(indexes.getString("INDEX_NAME")))found=true;}
  try(Statement statement=connection.createStatement()){
   if(found)statement.execute(mysql?"DROP INDEX idx_record_field_search ON crm_record_fields":"DROP INDEX idx_record_field_search");
   statement.execute(mysql?"ALTER TABLE crm_record_fields MODIFY COLUMN text_value LONGTEXT NULL":"ALTER TABLE crm_record_fields ALTER COLUMN text_value LONGVARCHAR");
   statement.execute(mysql?"CREATE INDEX idx_record_field_search ON crm_record_fields(field_key,text_value(191))":"CREATE INDEX idx_record_field_search ON crm_record_fields(field_key)");
  }
  ObjectMapper mapper=new ObjectMapper();long last=0;
  while(true){Map<Long,JsonNode> records=new LinkedHashMap<>();try(PreparedStatement select=connection.prepareStatement("SELECT id,data_json FROM crm_records WHERE id>? ORDER BY id LIMIT 100")){select.setLong(1,last);try(ResultSet rows=select.executeQuery()){while(rows.next())records.put(rows.getLong(1),mapper.readTree(rows.getString(2)));}}if(records.isEmpty())break;
   for(Map.Entry<Long,JsonNode> record:records.entrySet()){List<Object[]> fields=new ArrayList<>();try(PreparedStatement select=connection.prepareStatement("SELECT id,field_key FROM crm_record_fields WHERE record_id=? AND text_value IS NOT NULL")){select.setLong(1,record.getKey());try(ResultSet rows=select.executeQuery()){while(rows.next())fields.add(new Object[]{rows.getLong(1),rows.getString(2)});}}
    try(PreparedStatement update=connection.prepareStatement("UPDATE crm_record_fields SET text_value=? WHERE id=?")){for(Object[] field:fields){JsonNode value=record.getValue().get(field[1].toString());update.setString(1,value==null||value.isNull()?null:value.asText());update.setLong(2,(Long)field[0]);update.addBatch();}update.executeBatch();}last=record.getKey();
   }
  }
 }
}
