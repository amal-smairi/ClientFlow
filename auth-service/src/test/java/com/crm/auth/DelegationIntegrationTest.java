package com.crm.auth;
import com.crm.auth.entity.*;
import com.crm.auth.repository.*;
import com.crm.auth.service.ResetMailTransport;
import com.crm.auth.config.JwtTokenProvider;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class DelegationIntegrationTest {
 @Autowired MockMvc mvc;
 @Autowired ObjectMapper json;
 @Autowired UserRepository users;
 @Autowired AuthMailOutboxRepository outbox;
 @Autowired PasswordResetTokenRepository recovery;
 @Autowired JwtTokenProvider tokens;
 @Autowired Environment env;
 @MockBean ResetMailTransport mail;
 private String admin,company;
 private long adminId;
 private static final String PASSWORD="Password-for-tests-2026";
 @BeforeEach void setup()throws Exception{outbox.deleteAll();recovery.deleteAll();users.deleteAll();mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration("admin",null))).andExpect(status().isCreated());User user=users.findByUsername("admin").get();adminId=user.getId();company=user.getCompanyId();admin=login("admin");}
 @Test void delegatedAdminCanReadReferencesButCannotUseOtherAdministrativeActions()throws Exception{
  String scoped=mint(adminId,"POST","/api/v1/leads");io.jsonwebtoken.Claims claims=tokens.readClaims(scoped);assertEquals("uniq-crm-delegated",claims.getIssuer());assertEquals("POST",claims.get("scopeMethod"));assertEquals("/api/v1/leads",claims.get("scopePath"));assertEquals(adminId,claims.get("uid",Number.class).longValue());assertEquals("platform-service",claims.get("delegatedBy"));assertEquals(60000,claims.getExpiration().getTime()-claims.getIssuedAt().getTime());
  mvc.perform(get("/api/auth/me").header("Authorization",bearer(scoped))).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(adminId));mvc.perform(get("/api/auth/users").header("Authorization",bearer(scoped))).andExpect(status().isOk());mvc.perform(get("/api/auth/users/company/"+company).header("Authorization",bearer(scoped))).andExpect(status().isOk());
  mvc.perform(get("/api/v1/auth/profiles").header("Authorization",bearer(scoped))).andExpect(status().isForbidden());mvc.perform(post("/api/auth/logout").header("Authorization",bearer(scoped))).andExpect(status().isForbidden());mvc.perform(put("/api/auth/users/"+adminId+"/role").header("Authorization",bearer(scoped)).contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_USER\"}")).andExpect(status().isForbidden());mvc.perform(get("/api/auth/users/company/other-company").header("Authorization",bearer(scoped))).andExpect(status().isForbidden());
 }
 @Test void delegationRequiresFreshEnabledUserPermissionAndTrustedService()throws Exception{
  member("sales","ROLE_SALES");User sales=users.findByUsername("sales").get();String delegated=mint(sales.getId(),"GET","/api/v1/deals/42/access");mvc.perform(get("/api/auth/me").header("Authorization",bearer(delegated))).andExpect(status().isOk());
  String request=request(sales.getId(),"POST","/api/v1/leads");mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isForbidden());mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("integration-service"))).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isForbidden());
  mvc.perform(put("/api/auth/users/"+sales.getId()+"/enabled").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}")).andExpect(status().isOk());mvc.perform(get("/api/auth/me").header("Authorization",bearer(delegated))).andExpect(status().isUnauthorized());mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("workflow-service"))).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isForbidden());
  member("ordinary","ROLE_USER");mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("platform-service"))).contentType(MediaType.APPLICATION_JSON).content(request(users.findByUsername("ordinary").get().getId(),"POST","/api/v1/leads"))).andExpect(status().isForbidden());
 }
 @Test void arbitraryConfigurationExportConversionAndMalformedScopesAreRejected()throws Exception{
  for(String path:Arrays.asList("https://evil.test/api/v1/leads","/api/auth/users","/api/v1/pipelines","/api/v1/leads/42/convert","/api/v1/leads/export","/api/v1/leads?filter=anything","/api/v1/leads/%2e%2e","/api/v1/platform/records/custom-modules","/api/v1/solutions","/api/v1/platform/records/leads","/api/v1/leads/9223372036854775808","/api/v1/leads/"))mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("platform-service"))).contentType(MediaType.APPLICATION_JSON).content(request(adminId,"GET",path))).andExpect(status().isBadRequest());
  for(String[] scope:new String[][]{{"POST","/api/v1/leads/42"},{"PUT","/api/v1/leads"},{"DELETE","/api/v1/leads"},{"POST","/api/v1/leads/42/access"}})mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("workflow-service"))).contentType(MediaType.APPLICATION_JSON).content(request(adminId,scope[0],scope[1]))).andExpect(status().isBadRequest());
 }
 @Test void inventoryAndStoredRecordScopesAreMintedWithoutBroadeningMutations()throws Exception{
  assertNotNull(mint(adminId,"PUT","/api/v1/quotes/42"));assertNotNull(mint(adminId,"GET","/api/v1/platform/records/templates/42"));assertNotNull(mint(adminId,"GET","/api/v1/platform/records/products/42/access"));
  mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("platform-service"))).contentType(MediaType.APPLICATION_JSON).content(request(adminId,"GET","/api/v1/leads").replace(company,"other-company"))).andExpect(status().isForbidden());
 }
 @Test void analyticsDelegationIsAdminOnlyAndCannotExpandToCrmMutations()throws Exception{
  String path="/api/v1/analytics/reports/42/run";
  JsonNode issued=json.readTree(mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("analytics-service"))).contentType(MediaType.APPLICATION_JSON).content(request(adminId,"GET",path))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
  String delegated=issued.path("token").asText();assertEquals("analytics-service",tokens.readClaims(delegated).get("delegatedBy"));
  mvc.perform(get("/api/auth/me").header("Authorization",bearer(delegated))).andExpect(status().isOk());
  mvc.perform(get("/api/v1/auth/profiles").header("Authorization",bearer(delegated))).andExpect(status().isForbidden());
  mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("platform-service"))).contentType(MediaType.APPLICATION_JSON).content(request(adminId,"GET",path))).andExpect(status().isBadRequest());
  for(String[] scope:new String[][]{{"POST","/api/v1/leads"},{"GET","/api/v1/leads"},{"POST",path},{"GET","/api/v1/analytics/reports/42/export"}})mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("analytics-service"))).contentType(MediaType.APPLICATION_JSON).content(request(adminId,scope[0],scope[1]))).andExpect(status().isBadRequest());
  member("sales-report","ROLE_SALES");mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("analytics-service"))).contentType(MediaType.APPLICATION_JSON).content(request(users.findByUsername("sales-report").get().getId(),"GET",path))).andExpect(status().isForbidden());
  User disabled=users.findById(adminId).get();disabled.setEnabled(false);users.saveAndFlush(disabled);
  mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("analytics-service"))).contentType(MediaType.APPLICATION_JSON).content(request(adminId,"GET",path))).andExpect(status().isForbidden());
  mvc.perform(get("/api/auth/me").header("Authorization",bearer(delegated))).andExpect(status().isUnauthorized());
 }
 private String mint(long user,String method,String path)throws Exception{JsonNode result=json.readTree(mvc.perform(post("/api/auth/internal/delegations").header("Authorization",bearer(service("platform-service"))).contentType(MediaType.APPLICATION_JSON).content(request(user,method,path))).andExpect(status().isOk()).andExpect(jsonPath("$.expiresIn").value(60)).andReturn().getResponse().getContentAsString());return result.path("token").asText();}
 private String request(long user,String method,String path)throws Exception{Map<String,Object> input=new LinkedHashMap<>();input.put("companyId",company);input.put("userId",user);input.put("method",method);input.put("path",path);return json.writeValueAsString(input);}
 private String service(String name){Date now=new Date();return io.jsonwebtoken.Jwts.builder().setSubject("service:"+name).setIssuer("uniq-crm-internal").setIssuedAt(now).setExpiration(new Date(now.getTime()+300000)).claim("uid",0).claim("companyId",company).claim("roles",Collections.singletonList("ROLE_SERVICE")).signWith(io.jsonwebtoken.SignatureAlgorithm.HS512,env.getProperty("app.jwt.secret").getBytes(java.nio.charset.StandardCharsets.UTF_8)).compact();}
 private void member(String name,String role)throws Exception{mvc.perform(post("/api/auth/register").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(registration(name,role))).andExpect(status().isCreated());}
 private String registration(String name,String role)throws Exception{Map<String,Object> body=new LinkedHashMap<>();body.put("username",name);body.put("email",name+"@example.test");body.put("password",PASSWORD);body.put("fullName",name);body.put("companyName","Test Company");body.put("role",role);return json.writeValueAsString(body);}
 private String login(String name)throws Exception{return json.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\""+name+"\",\"password\":\""+PASSWORD+"\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("token").asText();}
 private String bearer(String value){return "Bearer "+value;}
}
