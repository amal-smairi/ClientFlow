package com.crm.sales;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import java.sql.*;
class SalesMigrationTest {
 @Test void migrationPreservesDealIdsAmountsAndPipelineNames()throws Exception{
  String url="jdbc:h2:mem:sales-legacy-migration;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=VALUE,POSITION";
  Flyway.configure().dataSource(url,"sa","").locations("classpath:db/migration","classpath:db/common").target(MigrationVersion.fromVersion("1")).load().migrate();
  try(Connection c=DriverManager.getConnection(url,"sa","");Statement s=c.createStatement()){
   for(String field:new String[]{"pipeline_id","account_id","currency","closed_at","row_version"})s.execute("ALTER TABLE deals DROP COLUMN "+field);
   s.execute("INSERT INTO deals(id,title,value,stage,company_id,pipeline_name,created_at,is_deleted) VALUES(301,'Existing won',1250.75,'CLOSED_WON','org-a','Enterprise','2026-12-31 10:00:00',FALSE),(302,'Existing open',249.25,'PROPOSAL','org-a','Enterprise','2026-12-31 10:00:00',FALSE)");
   s.execute("INSERT INTO opportunities(id,name,amount,company_id,status,is_deleted) VALUES(401,'Existing opportunity',1250.75,'org-a','OPEN',FALSE)");
  }
  Flyway.configure().dataSource(url,"sa","").locations("classpath:db/migration","classpath:db/common").load().migrate();
  try(Connection c=DriverManager.getConnection(url,"sa","");Statement s=c.createStatement()){
   try(ResultSet r=s.executeQuery("SELECT value,stage,currency,closed_at,probability FROM deals WHERE id=301")){assertTrue(r.next());assertEquals(0,new java.math.BigDecimal("1250.75").compareTo(r.getBigDecimal(1)));assertEquals("CLOSED_WON",r.getString(2));assertEquals("INR",r.getString(3));assertNotNull(r.getTimestamp(4));assertEquals(100,r.getInt(5));}
   for(String table:new String[]{"deals","deal_stage_history"}){
    try(ResultSet columns=c.getMetaData().getColumns(c.getCatalog(),null,table,"value")){assertTrue(columns.next());assertEquals(28,columns.getInt("COLUMN_SIZE"));assertEquals(8,columns.getInt("DECIMAL_DIGITS"));}
   }
   try(ResultSet r=s.executeQuery("SELECT value FROM deal_stage_history WHERE deal_id=301")){assertTrue(r.next());assertEquals(0,new java.math.BigDecimal("1250.75").compareTo(r.getBigDecimal(1)));}
   try(ResultSet columns=c.getMetaData().getColumns(c.getCatalog(),null,"opportunities","amount")){assertTrue(columns.next());assertEquals(28,columns.getInt("COLUMN_SIZE"));assertEquals(8,columns.getInt("DECIMAL_DIGITS"));}
   try(ResultSet r=s.executeQuery("SELECT amount,company_id,status FROM opportunities WHERE id=401")){assertTrue(r.next());assertEquals(0,new java.math.BigDecimal("1250.75").compareTo(r.getBigDecimal(1)));assertEquals("org-a",r.getString(2));assertEquals("OPEN",r.getString(3));}
   try(ResultSet r=s.executeQuery("SELECT COUNT(DISTINCT pipeline_id) FROM deals")){r.next();assertEquals(1,r.getInt(1));}
   try(ResultSet r=s.executeQuery("SELECT name FROM pipelines")){r.next();assertEquals("Enterprise",r.getString(1));}
   try(ResultSet r=s.executeQuery("SELECT COUNT(*) FROM pipeline_stages")){r.next();assertEquals(6,r.getInt(1));}
   try(ResultSet r=s.executeQuery("SELECT COUNT(*) FROM deal_stage_history")){r.next();assertEquals(2,r.getInt(1));}
  }
 }
}
