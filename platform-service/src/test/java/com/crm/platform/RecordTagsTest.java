package com.crm.platform;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.platform.controller.RecordTagsController;
import com.crm.platform.service.PlatformRecords;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:tag-tests;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","eureka.client.enabled=false","spring.cloud.discovery.enabled=false","app.jwt.secret=test-only-64-byte-signing-material-abcdefghijklmnopqrstuvwxyz-0123456789","crm.outbox.enabled=false","crm.sample-data.dispatch-enabled=false"})
class RecordTagsTest {
 @Autowired RecordTagsController tags;@Autowired PlatformRecords records;@Autowired JdbcTemplate jdbc;ActorContext.Scope scope;
 Map<String,Object> map(Object... values){Map<String,Object> out=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)out.put(values[i].toString(),values[i+1]);return out;}
 long id(Map<String,Object> row){return ((Number)row.get("id")).longValue();}
 @BeforeEach void before(){jdbc.update("DELETE FROM record_tag_links");jdbc.update("DELETE FROM record_tags");jdbc.update("DELETE FROM crm_record_fields");jdbc.update("DELETE FROM crm_records");scope=ActorContext.with(new Actor(1,"company-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"user"));}
 @AfterEach void after(){scope.close();}
 Map<String,Object> article(){return records.create("solutions",map("title","Fixture","status","DRAFT","question","Q","answer","A"));}
 @Test void labelsPersistAndCanBeRemovedFromRecord(){long record=id(article());Map<String,Object> tag=tags.create(map("module","solutions","name","Priority","color","#5d2a1a"));assertEquals(1,tags.set("solutions",record,map("tagIds",Collections.singletonList(id(tag)))).size());assertEquals("Priority",tags.tags("solutions",record).get(0).get("name"));assertEquals(0,tags.set("solutions",record,map("tagIds",Collections.emptyList())).size());}
 @Test void crossCompanyAndCrossModuleLabelsAreRejected(){long record=id(article());long tag=id(tags.create(map("module","documents","name","Other")));assertThrows(ApiException.class,()->tags.set("solutions",record,map("tagIds",Collections.singletonList(tag))));try(ActorContext.Scope other=ActorContext.with(new Actor(2,"company-b",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"other"))){assertEquals(0,tags.catalog("solutions").size());assertThrows(ApiException.class,()->tags.tags("solutions",record));}}
 @Test void nonOwnerCannotChangeTagsAndHiddenTagFieldCannotBeRead(){long record=id(article());try(ActorContext.Scope other=ActorContext.with(new Actor(2,"company-a",Collections.singleton("ROLE_SUPPORT"),new HashSet<>(Arrays.asList("READ_TICKETS","WRITE_TICKETS")),"other"))){assertEquals(403,assertThrows(ApiException.class,()->tags.set("solutions",record,map("tagIds",Collections.emptyList()))).getStatus());}try(ActorContext.Scope hidden=ActorContext.with(new Actor(1,"company-a",Collections.singleton("ROLE_SUPPORT"),Collections.singleton("READ_TICKETS"),"other",null,new AccessContext(map("fieldPermissions",map("solutions",map("tags",map("read",false)))))))){assertThrows(ApiException.class,()->tags.tags("solutions",record));}}
 @Test void invalidColorAndControlCharactersFailValidation(){assertThrows(ApiException.class,()->tags.create(map("module","solutions","name","Priority","color","url(javascript:1)")));assertThrows(ApiException.class,()->tags.create(map("module","solutions","name","Bad\nTag")));}
}
