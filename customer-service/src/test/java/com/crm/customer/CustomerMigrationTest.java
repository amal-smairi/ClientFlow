package com.crm.customer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import java.sql.*;
class CustomerMigrationTest {
 @Test void migrationPreservesContactsAndReportsAmbiguousCompanyNames()throws Exception{
  String url="jdbc:h2:mem:customer-legacy-migration;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE";
  Flyway.configure().dataSource(url,"sa","").locations("classpath:db/migration","classpath:db/common").target(MigrationVersion.fromVersion("1")).load().migrate();
  try(Connection c=DriverManager.getConnection(url,"sa","");Statement s=c.createStatement()){
   s.execute("ALTER TABLE customers DROP COLUMN account_id");s.execute("ALTER TABLE customers DROP COLUMN row_version");
   s.execute("ALTER TABLE leads DROP COLUMN converted_account_id");s.execute("ALTER TABLE leads DROP COLUMN converted_deal_id");s.execute("ALTER TABLE leads DROP COLUMN row_version");
   s.execute("INSERT INTO customers(id,first_name,last_name,email,company,company_id,assigned_to,is_deleted) VALUES(101,'Ada','L','ada@legacy.test','Acme','org-a',2,FALSE),(102,'Alan','T','alan@legacy.test','ACME','org-a',2,FALSE),(103,'Grace','H','grace@legacy.test','Stable Ltd','org-a',2,FALSE),(104,'Katherine','J','k@legacy.test','Stable Ltd','org-a',2,FALSE)");
   s.execute("INSERT INTO leads(id,first_name,last_name,company_id,is_converted,is_deleted) VALUES(55,'Existing','Lead','org-a',FALSE,FALSE)");
   s.execute("INSERT INTO activities(id,type,description,company_id,performed_by) VALUES(42,'CALL','Old call','org-a',2)");
  }
  Flyway.configure().dataSource(url,"sa","").locations("classpath:db/migration","classpath:db/common").load().migrate();
  try(Connection c=DriverManager.getConnection(url,"sa","");Statement s=c.createStatement()){
   try(ResultSet r=s.executeQuery("SELECT COUNT(*) FROM customers WHERE id IN(101,102,103,104)")){r.next();assertEquals(4,r.getInt(1));}
   try(ResultSet r=s.executeQuery("SELECT COUNT(*) FROM customer_account_migration_review")){r.next();assertEquals(2,r.getInt(1));}
   try(ResultSet r=s.executeQuery("SELECT COUNT(DISTINCT account_id) FROM customers WHERE id IN(103,104)")){r.next();assertEquals(1,r.getInt(1));}
   try(ResultSet r=s.executeQuery("SELECT COUNT(*) FROM customers WHERE id IN(101,102) AND account_id IS NULL")){r.next();assertEquals(2,r.getInt(1));}
   try(ResultSet r=s.executeQuery("SELECT subject,status,assigned_to FROM activities WHERE id=42")){assertTrue(r.next());assertEquals("Old call",r.getString(1));assertEquals("COMPLETED",r.getString(2));assertEquals(2,r.getLong(3));}
   try(ResultSet r=s.executeQuery("SELECT first_name,row_version FROM leads WHERE id=55")){assertTrue(r.next());assertEquals("Existing",r.getString(1));assertEquals(0,r.getLong(2));}
  }
 }
}
