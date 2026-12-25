package com.crm.auth;
import com.crm.auth.entity.*;
import com.crm.auth.repository.*;
import com.crm.auth.service.*;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class AccessConfigurationTest {
 @Autowired MockMvc mvc;
 @Autowired ObjectMapper json;
 @Autowired UserRepository users;
 @Autowired RoleRepository coarseRoles;
 @Autowired AccessProfileRepository profiles;
 @Autowired JdbcTemplate jdbc;
 @MockBean ResetMailTransport mail;
 private String admin;
 private static final String PASSWORD="Password-for-tests-2026";
 @BeforeEach void setup()throws Exception{for(String table:Arrays.asList("auth_mail_outbox","auth_recovery_tokens","identity_access_audit","identity_sharing_defaults","identity_organization_roles","identity_access_profiles"))jdbc.update("DELETE FROM "+table);users.deleteAll();mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration("admin",null))).andExpect(status().isCreated());admin=login("admin");}
 @Test void profilesReplaceCoarsePermissionsAndExposeFieldPoliciesWhileDirectGrantsStayExplicit()throws Exception{
  member("sales","ROLE_SALES");long userId=users.findByUsername("sales").get().getId();JsonNode profile=createProfile("{\"name\":\"Read-only sales\",\"permissions\":[\"READ_CUSTOMERS\",\"READ_DEALS\"],\"fieldPermissions\":{\"leads\":{\"email\":{\"read\":false,\"write\":false},\"score\":{\"read\":true,\"write\":false}}}}");assign(userId,profile.path("id").asLong(),null);String sales=login("sales");mvc.perform(get("/api/auth/me").header("Authorization",bearer(sales))).andExpect(status().isOk()).andExpect(jsonPath("$.profileId").value(profile.path("id").asInt())).andExpect(jsonPath("$.permissions.length()").value(2)).andExpect(jsonPath("$.fieldPermissions.leads.email.read").value(false));
  mvc.perform(put("/api/auth/users/"+userId+"/permissions").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"permission\":\"WRITE_DEALS\"}")).andExpect(status().isOk());sales=login("sales");mvc.perform(get("/api/auth/me").header("Authorization",bearer(sales))).andExpect(jsonPath("$.permissions.length()").value(3)).andExpect(jsonPath("$.directPermissions[0]").value("WRITE_DEALS"));
 }
 @Test void hierarchyIncludesDescendantsAndExcludesPeersAndCannotCycle()throws Exception{
  member("manager","ROLE_SALES");member("representative","ROLE_SALES");member("peer","ROLE_SALES");long managerId=users.findByUsername("manager").get().getId(),repId=users.findByUsername("representative").get().getId(),peerId=users.findByUsername("peer").get().getId();long top=createRole("Managers",null),child=createRole("Representatives",top);assign(managerId,null,top);assign(repId,null,child);assign(peerId,null,top);
  mvc.perform(get("/api/auth/me").header("Authorization",bearer(login("manager")))).andExpect(status().isOk()).andExpect(jsonPath("$.managedUserIds.length()").value(1)).andExpect(jsonPath("$.managedUserIds[0]").value(repId));
  mvc.perform(put("/api/v1/auth/organization-roles/"+top).header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Managers\",\"parentId\":"+child+"}")).andExpect(status().isBadRequest());mvc.perform(delete("/api/v1/auth/organization-roles/"+top).header("Authorization",bearer(admin))).andExpect(status().isConflict());
 }
 @Test void accessConfigurationRequiresAdminAndRejectsCrossCompanyAssignments()throws Exception{
  member("sales","ROLE_SALES");String sales=login("sales");mvc.perform(get("/api/v1/auth/profiles").header("Authorization",bearer(sales))).andExpect(status().isForbidden());mvc.perform(post("/api/v1/auth/profiles").header("Authorization",bearer(sales)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Escalate\",\"permissions\":[\"MANAGE_USERS\"]}")).andExpect(status().isForbidden());
  AccessProfile foreign=new AccessProfile();foreign.setCompanyId("other-company");foreign.setName("Foreign");foreign.setPermissionsJson("[]");foreign.setFieldPermissionsJson("{}");profiles.saveAndFlush(foreign);long id=users.findByUsername("sales").get().getId();mvc.perform(put("/api/v1/auth/users/"+id+"/access-profile").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"profileId\":"+foreign.getId()+"}")).andExpect(status().isNotFound());assertNull(users.findById(id).get().getProfileId());
 }
 @Test void profileMutationRevokesSessionsAndAssignedProfilesCannotBeDeleted()throws Exception{
  member("sales","ROLE_SALES");long user=users.findByUsername("sales").get().getId();JsonNode profile=createProfile("{\"name\":\"Sales custom\",\"permissions\":[\"READ_DEALS\",\"WRITE_DEALS\"]}");long id=profile.path("id").asLong();assign(user,id,null);String oldSession=login("sales");mvc.perform(put("/api/v1/auth/profiles/"+id).header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Sales custom\",\"permissions\":[\"READ_DEALS\"],\"rowVersion\":"+profile.path("rowVersion").asLong()+"}")).andExpect(status().isOk());mvc.perform(get("/api/auth/me").header("Authorization",bearer(oldSession))).andExpect(status().isUnauthorized());mvc.perform(delete("/api/v1/auth/profiles/"+id).header("Authorization",bearer(admin))).andExpect(status().isConflict());assign(user,null,null);mvc.perform(delete("/api/v1/auth/profiles/"+id).header("Authorization",bearer(admin))).andExpect(status().isNoContent());
 }
 @Test void sharingAndFieldPolicyValidationAreTypedAndAuditIsAppendOnly()throws Exception{
  mvc.perform(put("/api/v1/auth/sharing-defaults").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"customers\":{\"read\":\"HIERARCHY\",\"write\":\"HIERARCHY\"},\"cases\":{\"read\":\"OWNER\",\"write\":\"OWNER\"}}")).andExpect(status().isOk()).andExpect(jsonPath("$.contacts.read").value("HIERARCHY")).andExpect(jsonPath("$.tickets.read").value("OWNER"));mvc.perform(get("/api/auth/me").header("Authorization",bearer(admin))).andExpect(jsonPath("$.moduleSharing.contacts.write").value("HIERARCHY"));mvc.perform(put("/api/v1/auth/sharing-defaults").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"leads\":{\"read\":\"ALL\",\"write\":\"ORG\"}}")).andExpect(status().isBadRequest());
  mvc.perform(post("/api/v1/auth/profiles").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Invalid\",\"permissions\":[\"UNKNOWN_PERMISSION\"]}")).andExpect(status().isBadRequest());mvc.perform(post("/api/v1/auth/profiles").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Invalid fields\",\"permissions\":[],\"fieldPermissions\":{\"leads\":{\"email\":{\"read\":false,\"write\":true}}}}")).andExpect(status().isBadRequest());mvc.perform(get("/api/v1/auth/access-audit").header("Authorization",bearer(admin))).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].action").value("SHARING_DEFAULTS_UPDATED"));
 }
 @Test void duplicateNamesAndStaleConfigurationVersionsFailWithoutOverwriting()throws Exception{
  JsonNode profile=createProfile("{\"name\":\"Read only\",\"permissions\":[]}");long id=profile.path("id").asLong();mvc.perform(post("/api/v1/auth/profiles").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"read ONLY\",\"permissions\":[]}")).andExpect(status().isConflict());mvc.perform(put("/api/v1/auth/profiles/"+id).header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Changed\",\"permissions\":[],\"rowVersion\":999}")).andExpect(status().isConflict());assertEquals("Read only",profiles.findById(id).get().getName());
 }
 private JsonNode createProfile(String body)throws Exception{return json.readTree(mvc.perform(post("/api/v1/auth/profiles").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());}
 private long createRole(String name,Long parent)throws Exception{return json.readTree(mvc.perform(post("/api/v1/auth/organization-roles").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\""+name+"\",\"parentId\":"+parent+"}")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).path("id").asLong();}
 private void assign(long user,Long profile,Long role)throws Exception{mvc.perform(put("/api/v1/auth/users/"+user+"/access-profile").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"profileId\":"+profile+",\"organizationRoleId\":"+role+"}")).andExpect(status().isOk());}
 private void member(String name,String role)throws Exception{mvc.perform(post("/api/auth/register").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(registration(name,role))).andExpect(status().isCreated());}
 private String registration(String name,String role)throws Exception{Map<String,Object> value=new LinkedHashMap<>();value.put("username",name);value.put("email",name+"@example.test");value.put("password",PASSWORD);value.put("fullName",name);value.put("companyName","Test Org");value.put("role",role);return json.writeValueAsString(value);}
 private String login(String name)throws Exception{return json.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\""+name+"\",\"password\":\""+PASSWORD+"\"}")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("token").asText();}
 private String bearer(String value){return "Bearer "+value;}
}
