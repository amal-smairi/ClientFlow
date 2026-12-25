package com.crm.platform;

import com.crm.common.security.*;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:view-tests;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","eureka.client.enabled=false","spring.cloud.discovery.enabled=false","app.jwt.secret=test-only-64-byte-signing-material-abcdefghijklmnopqrstuvwxyz-0123456789","crm.outbox.enabled=false","crm.imports.dispatch-enabled=false","crm.sample-data.dispatch-enabled=false"})
@AutoConfigureMockMvc
class SavedViewsTest {
 @Autowired MockMvc mvc;@Autowired JdbcTemplate jdbc;@Autowired ObjectMapper json;@MockBean ActorVerifier verifier;
 private Map<String,Object> map(Object... values){Map<String,Object> result=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)result.put(values[i].toString(),values[i+1]);return result;}
 private Actor actor(long id,String company,Map<String,Object> metadata){return new Actor(id,company,Collections.singleton("ROLE_SUPPORT"),new HashSet<>(Arrays.asList("READ_TICKETS","READ_CUSTOMERS")),"user",null,new AccessContext(metadata));}
 @BeforeEach void setup(){jdbc.update("DELETE FROM saved_views");when(verifier.verify("user")).thenReturn(actor(7,"company-a",Collections.emptyMap()));when(verifier.verify("other")).thenReturn(actor(8,"company-a",Collections.emptyMap()));when(verifier.verify("foreign")).thenReturn(actor(7,"company-b",Collections.emptyMap()));}
 private org.springframework.test.web.servlet.ResultActions save(String module,Map<String,Object> configuration)throws Exception{return mvc.perform(post("/api/v1/platform/views/"+module).header("Authorization","Bearer user").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(map("name","My view","configuration",configuration))));}
 @Test void savedStatusSurvivesReloadAndIsStoredAsATypedFilterForItsOwnerOnly()throws Exception{JsonNode saved=json.readTree(save("solutions",map("filterValue","DRAFT","search","how","columns",Arrays.asList("title","status"),"compact",true,"wrap",false,"sort","title,asc")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());assertEquals("DRAFT",saved.at("/configuration/filterValue").asText());assertEquals("status",saved.at("/configuration/filter/field").asText());assertEquals("EQ",saved.at("/configuration/filter/operator").asText());mvc.perform(get("/api/v1/platform/views/solutions").header("Authorization","Bearer user")).andExpect(jsonPath("$[0].configuration.filterValue").value("DRAFT"));for(String token:Arrays.asList("other","foreign"))mvc.perform(get("/api/v1/platform/views/solutions").header("Authorization","Bearer "+token)).andExpect(jsonPath("$.length()").value(0));mvc.perform(delete("/api/v1/platform/views/solutions/"+saved.path("id").asLong()).header("Authorization","Bearer other")).andExpect(status().isNotFound());assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM saved_views",Integer.class));}
 @Test void invalidTypedConditionsAndControlsAreRejectedBeforePersistence()throws Exception{save("leads",map("filter",map("field","annualRevenue","operator","GT","value","not a number"))).andExpect(status().isBadRequest());save("solutions",map("filter",map("operator","AND","conditions",Collections.emptyList()))).andExpect(status().isBadRequest());save("solutions",map("filterValue","NOT_REAL")).andExpect(status().isBadRequest());save("solutions",map("columns",Arrays.asList("title","companyId"))).andExpect(status().isBadRequest());save("solutions",map("compact","false")).andExpect(status().isBadRequest());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM saved_views",Integer.class));}
 @Test void currentModuleAndFieldPermissionsApplyToSavedViews()throws Exception{when(verifier.verify("user")).thenReturn(actor(7,"company-a",map("fieldPermissions",map("solutions",map("question",map("read",false))))));save("solutions",map("columns",Collections.singletonList("question"))).andExpect(status().isForbidden());save("solutions",map("filter",map("field","question","operator","EQ","value","secret guess"))).andExpect(status().isForbidden());when(verifier.verify("user")).thenReturn(new Actor(7,"company-a",Collections.singleton("ROLE_USER"),Collections.emptySet(),"user"));mvc.perform(get("/api/v1/platform/views/solutions").header("Authorization","Bearer user")).andExpect(status().isForbidden());save("solutions",map("columns",Collections.singletonList("title"))).andExpect(status().isForbidden());assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM saved_views",Integer.class));}
 @Test void ownerCanCustomizeTheSameViewAndReloadItsConfiguration()throws Exception{
  JsonNode saved=json.readTree(save("solutions",map("columns",Arrays.asList("title","status"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
  long id=saved.path("id").asLong();
  mvc.perform(put("/api/v1/platform/views/solutions/"+id).header("Authorization","Bearer user").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(map("name","My published solutions","configuration",map("filterValue","PUBLISHED","columns",Collections.singletonList("title"),"sort","title,asc","size",10)))))
    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id)).andExpect(jsonPath("$.name").value("My published solutions"));
  mvc.perform(get("/api/v1/platform/views/solutions").header("Authorization","Bearer user")).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].configuration.filter.value").value("PUBLISHED")).andExpect(jsonPath("$[0].configuration.size").value(10));
 }
 @Test void customizingRejectsOtherOwnersCompaniesAndModulesWithoutChangingTheOriginal()throws Exception{
  JsonNode saved=json.readTree(save("solutions",map("columns",Collections.singletonList("title"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
  long id=saved.path("id").asLong();String body=json.writeValueAsString(map("name","Changed","configuration",map("columns",Collections.singletonList("title"))));
  for(String token:Arrays.asList("other","foreign"))mvc.perform(put("/api/v1/platform/views/solutions/"+id).header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNotFound());
  mvc.perform(put("/api/v1/platform/views/cases/"+id).header("Authorization","Bearer user").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNotFound());
  mvc.perform(get("/api/v1/platform/views/solutions").header("Authorization","Bearer user")).andExpect(jsonPath("$[0].name").value("My view"));
 }
 @Test void invalidOrNewlyForbiddenCustomizationDoesNotOverwriteStoredView()throws Exception{
  JsonNode saved=json.readTree(save("solutions",map("columns",Collections.singletonList("title"))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
  String path="/api/v1/platform/views/solutions/"+saved.path("id").asLong();
  mvc.perform(put(path).header("Authorization","Bearer user").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(map("name","Invalid","configuration",map("filterValue","NOT_REAL"))))).andExpect(status().isBadRequest());
  when(verifier.verify("user")).thenReturn(new Actor(7,"company-a",Collections.singleton("ROLE_USER"),Collections.emptySet(),"user"));
  mvc.perform(put(path).header("Authorization","Bearer user").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(map("name","Forbidden","configuration",map("columns",Collections.singletonList("title")))))).andExpect(status().isForbidden());
  assertEquals("My view",jdbc.queryForObject("SELECT name FROM saved_views",String.class));
 }

}
