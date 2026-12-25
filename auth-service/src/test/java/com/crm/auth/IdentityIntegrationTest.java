package com.crm.auth;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.crm.auth.config.JwtTokenProvider;
import com.crm.auth.entity.*;
import com.crm.auth.repository.*;
import com.crm.auth.service.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class IdentityIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired PasswordResetTokenRepository recoveryTokens;
    @Autowired AuthMailOutboxRepository outbox;
    @Autowired PasswordEncoder passwords;
    @Autowired AuthPayloadCipher cipher;
    @Autowired JwtTokenProvider jwt;
    @Autowired org.springframework.core.env.Environment env;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @MockBean ResetMailTransport mail;
    private static final String PASSWORD="Password-for-tests-2026";
    @BeforeEach void clearUsers() {
        outbox.deleteAll();recoveryTokens.deleteAll();users.deleteAll();
    }
    @Test void onlyFirstPublicRegistrationBootstrapsAndIgnoresSpoofedRoleAndCompany() throws Exception {
        mvc.perform(get("/api/auth/bootstrap")).andExpect(status().isOk()).andExpect(jsonPath("$.registrationOpen").value(true));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(registration("admin","ROLE_SUPPORT","untrusted-company"))))
            .andExpect(status().isCreated());
        User admin=users.findByUsername("admin").get();
        assertThat(admin.getCompanyId()).isNotEqualTo("untrusted-company");
        String token=login("admin",PASSWORD);
        assertThat(jwt.readClaims(token).get("roles",java.util.List.class)).contains("ROLE_ADMIN");
        assertThat(jwt.readClaims(token).get("uid",Number.class).longValue()).isEqualTo(admin.getId());
        assertThat(jwt.readClaims(token).get("companyId",String.class)).isEqualTo(admin.getCompanyId());
        mvc.perform(get("/api/v1/auth/bootstrap")).andExpect(jsonPath("$.registrationOpen").value(false));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(registration("attacker","ROLE_ADMIN",admin.getCompanyId()))))
            .andExpect(status().isForbidden());
        assertThat(users.count()).isEqualTo(1);
    }
    @Test void simultaneousValidLoginsDoNotRaceTheUserProfileVersion() throws Exception {
        bootstrap();User user=users.findByUsername("admin").get();
        Long version=jdbc.queryForObject("SELECT row_version FROM users WHERE id=?",Long.class,user.getId());
        long tokenVersion=user.getTokenVersion();
        java.util.concurrent.CountDownLatch start=new java.util.concurrent.CountDownLatch(1);
        ExecutorService pool=Executors.newFixedThreadPool(4);
        try {
            java.util.List<Future<String>> results=new java.util.ArrayList<>();
            for(int i=0;i<4;i++)results.add(pool.submit(()->{start.await();return login("admin",PASSWORD);}));
            start.countDown();
            for(Future<String> result:results){String token=result.get(30,java.util.concurrent.TimeUnit.SECONDS);mvc.perform(get("/api/auth/me").header("Authorization",bearer(token))).andExpect(status().isOk());}
        }finally{pool.shutdownNow();}
        assertThat(jdbc.queryForObject("SELECT row_version FROM users WHERE id=?",Long.class,user.getId())).isEqualTo(version);
        assertThat(users.findById(user.getId()).get().getTokenVersion()).isEqualTo(tokenVersion);
        assertThat(jdbc.queryForObject("SELECT last_login_at FROM users WHERE id=?",java.sql.Timestamp.class,user.getId())).isNotNull();
    }
    @Test void unauthenticatedDirectoryAccessIsDenied() throws Exception {
        mvc.perform(get("/api/auth/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/users/company/some-company")).andExpect(status().isUnauthorized());
    }
    @Test void ordinaryUsersReadCompanyDirectoryButCannotMutateOtherUsers() throws Exception {
        String admin=bootstrap();Long adminId=users.findByUsername("admin").get().getId();
        createMember(admin,"sales","ROLE_SALES");String sales=login("sales",PASSWORD);
        mvc.perform(get("/api/auth/users").header("Authorization",bearer(sales)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].password").doesNotExist())
            .andExpect(jsonPath("$[0].directPermissions").isArray());
        mvc.perform(put("/api/auth/users/"+adminId+"/role").header("Authorization",bearer(sales))
            .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_ADMIN\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/users/"+adminId+"/permissions").header("Authorization",bearer(sales))
            .contentType(MediaType.APPLICATION_JSON).content("{\"permission\":\"MANAGE_USERS\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/users/"+adminId).header("Authorization",bearer(sales))
            .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Changed\"}"))
            .andExpect(status().isForbidden());
        assertThat(users.findById(adminId).get().getFullName()).isEqualTo("admin Example");
    }
    @Test void companyScopeCannotBeSelectedThroughRequestOrTargetId() throws Exception {
        String admin=bootstrap();User foreign=new User();foreign.setUsername("foreign");foreign.setEmail("foreign@example.test");
        foreign.setPassword(passwords.encode(PASSWORD));foreign.setCompanyId("other-company");
        foreign.setRoles(Collections.singleton(roles.findByName(Role.RoleName.ROLE_USER).get()));users.save(foreign);
        mvc.perform(get("/api/auth/users/company/other-company").header("Authorization",bearer(admin)))
            .andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/users/"+foreign.getId()+"/role").header("Authorization",bearer(admin))
            .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_SALES\"}"))
            .andExpect(status().isNotFound());
        mvc.perform(post("/api/auth/register").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(registration("crossorg","ROLE_USER","other-company"))))
            .andExpect(status().isForbidden());
    }
    @Test void disabledAccountCannotLoginOrUseAnExistingSession() throws Exception {
        String admin=bootstrap();createMember(admin,"sales","ROLE_SALES");String sales=login("sales",PASSWORD);
        Long salesId=users.findByUsername("sales").get().getId();
        mvc.perform(put("/api/auth/users/"+salesId+"/enabled").header("Authorization",bearer(admin))
            .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
            .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization",bearer(sales))).andExpect(status().isUnauthorized());
        expectLoginStatus("sales",PASSWORD,401);
    }
    @Test void roleChangesRevokeExistingSessionsAndLastAdminCannotBeRemoved() throws Exception {
        String admin=bootstrap();createMember(admin,"sales","ROLE_SALES");String sales=login("sales",PASSWORD);
        Long salesId=users.findByUsername("sales").get().getId();Long adminId=users.findByUsername("admin").get().getId();
        mvc.perform(put("/api/auth/users/"+salesId+"/role").header("Authorization",bearer(admin))
            .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_SUPPORT\"}"))
            .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization",bearer(sales))).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/auth/users/"+adminId+"/role").header("Authorization",bearer(admin))
            .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_USER\"}"))
            .andExpect(status().isConflict());
    }
    @Test void recoveryIsGenericEncryptedSingleUseAndRevokesSessions() throws Exception {
        String admin=bootstrap();
        String known=forgot("admin@example.test");String unknown=forgot("missing@example.test");assertThat(known).isEqualTo(unknown);
        assertThat(outbox.count()).isEqualTo(1);assertThat(recoveryTokens.count()).isEqualTo(1);
        String token=mailToken("admin@example.test");
        assertThat(recoveryTokens.findAll().get(0).getTokenHash()).isEqualTo(PasswordRecoveryService.hash(token));
        assertThat(outbox.findAll().get(0).getEncryptedPayload()).doesNotContain(token).doesNotContain("reset-password");
        reset(token,"A-new-test-password",false,200);
        mvc.perform(get("/api/auth/me").header("Authorization",bearer(admin))).andExpect(status().isUnauthorized());
        reset(token,"Another-new-password",false,400);
        expectLoginStatus("admin",PASSWORD,401);login("admin","A-new-test-password");
    }
    @Test void expiredRecoveryDoesNotChangePassword() throws Exception {
        bootstrap();forgot("admin@example.test");String token=mailToken("admin@example.test");
        PasswordResetToken stored=recoveryTokens.findAll().get(0);stored.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        recoveryTokens.save(stored);reset(token,"A-new-test-password",false,400);login("admin",PASSWORD);
    }
    @Test void adminInvitationActivatesOnlyThroughItsOwnSingleUseFlow() throws Exception {
        String admin=bootstrap();
        mvc.perform(post("/api/auth/invitations").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"invited@example.test\",\"fullName\":\"Invited User\",\"role\":\"ROLE_MARKETING\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.token").doesNotExist());
        User invited=users.findByEmailIgnoreCase("invited@example.test").get();assertThat(invited.isEnabled()).isFalse();
        assertThat(invited.getCompanyId()).isEqualTo(users.findByUsername("admin").get().getCompanyId());
        String token=mailToken("invited@example.test");reset(token,"A-new-test-password",false,400);
        reset(token,"A-new-test-password",true,200);reset(token,"Another-new-password",true,400);
        String session=login("invited@example.test","A-new-test-password");
        assertThat(jwt.readClaims(session).get("roles",java.util.List.class)).contains("ROLE_MARKETING");
    }
    @Test void logoutRevokesTheToken() throws Exception {
        String token=bootstrap();mvc.perform(post("/api/auth/logout").header("Authorization",bearer(token))).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization",bearer(token))).andExpect(status().isUnauthorized());
    }
    @Test void concurrentPublicRegistrationsCanCreateOnlyOneAdministrator() throws Exception {
        ExecutorService executor=Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> first=() -> mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(registration("first","ROLE_ADMIN",null)))).andReturn().getResponse().getStatus();
            Callable<Integer> second=() -> mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(registration("second","ROLE_ADMIN",null)))).andReturn().getResponse().getStatus();
            java.util.List<Future<Integer>> results=executor.invokeAll(Arrays.asList(first,second));
            assertThat(Arrays.asList(results.get(0).get(),results.get(1).get())).containsExactlyInAnyOrder(201,403);
            assertThat(users.count()).isEqualTo(1);
        } finally { executor.shutdownNow(); }
    }
    @Test void internalDeliveryAuthorizationUsesFreshPermissionsAndRejectsUserTokens()throws Exception {
        String admin=bootstrap();createMember(admin,"sales","ROLE_SALES");User sales=users.findByUsername("sales").get();String company=sales.getCompanyId();String service=internalToken(company,"integration-service","uniq-crm-internal",300000,0);
        String request="{\"companyId\":\""+company+"\",\"userId\":"+sales.getId()+",\"anyPermissions\":[\"WRITE_CUSTOMERS\",\"WRITE_DEALS\"]}";
        mvc.perform(post("/api/auth/internal/authorization").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/internal/authorization").header("Authorization",bearer(service)).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isOk()).andExpect(jsonPath("$.authorized").value(true)).andExpect(jsonPath("$.user").doesNotExist());
        mvc.perform(put("/api/auth/users/"+sales.getId()+"/role").header("Authorization",bearer(admin)).contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ROLE_USER\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/internal/authorization").header("Authorization",bearer(service)).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isOk()).andExpect(jsonPath("$.authorized").value(false));
    }
    @Test void internalAuthorizationIsCompanyScopedAndCannotReadUserDirectory()throws Exception {
        String admin=bootstrap();User user=users.findByUsername("admin").get();String token=internalToken(user.getCompanyId(),"workflow-service","uniq-crm-internal",300000,0);
        mvc.perform(get("/api/auth/users").header("Authorization",bearer(token))).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/internal/authorization").header("Authorization",bearer(token)).contentType(MediaType.APPLICATION_JSON).content("{\"companyId\":\"other-company\",\"userId\":"+user.getId()+",\"anyPermissions\":[\"WRITE_DEALS\"]}")).andExpect(status().isForbidden());
        createMember(admin,"sales","ROLE_SALES");User sales=users.findByUsername("sales").get();sales.setEnabled(false);users.save(sales);
        mvc.perform(post("/api/auth/internal/authorization").header("Authorization",bearer(token)).contentType(MediaType.APPLICATION_JSON).content("{\"companyId\":\""+user.getCompanyId()+"\",\"userId\":"+sales.getId()+",\"anyPermissions\":[\"WRITE_DEALS\"]}")).andExpect(status().isOk()).andExpect(jsonPath("$.authorized").value(false));
    }
    @Test void internalIssuerExpiryLifetimeAndServiceAllowlistAreValidated()throws Exception {
        bootstrap();User user=users.findByUsername("admin").get();String company=user.getCompanyId(),request="{\"companyId\":\""+company+"\",\"userId\":"+user.getId()+",\"anyPermissions\":[\"WRITE_DEALS\"]}";
        for(String token:Arrays.asList(internalToken(company,"integration-service","untrusted",300000,0),internalToken(company,"marketing-service","uniq-crm-internal",600000,0),internalToken(company,"marketing-service","uniq-crm-internal",300000,-600000)))mvc.perform(post("/api/auth/internal/authorization").header("Authorization",bearer(token)).contentType(MediaType.APPLICATION_JSON).content(request)).andExpect(status().isUnauthorized());
    }
    @Test void platformDelegationServiceCannotUseDeliveryAuthorizationEndpoint()throws Exception{bootstrap();User user=users.findByUsername("admin").get();mvc.perform(post("/api/auth/internal/authorization").header("Authorization",bearer(internalToken(user.getCompanyId(),"platform-service","uniq-crm-internal",300000,0))).contentType(MediaType.APPLICATION_JSON).content("{\"companyId\":\""+user.getCompanyId()+"\",\"userId\":"+user.getId()+",\"anyPermissions\":[\"WRITE_DEALS\"]}")).andExpect(status().isForbidden());}
    private String internalToken(String company,String service,String issuer,long ttl,long offset){java.util.Date now=new java.util.Date(System.currentTimeMillis()+offset);return io.jsonwebtoken.Jwts.builder().setSubject("service:"+service).setIssuer(issuer).setIssuedAt(now).setExpiration(new java.util.Date(now.getTime()+ttl)).claim("uid",0).claim("companyId",company).claim("roles",Collections.singletonList("ROLE_SERVICE")).signWith(io.jsonwebtoken.SignatureAlgorithm.HS512,env.getProperty("app.jwt.secret").getBytes(java.nio.charset.StandardCharsets.UTF_8)).compact();}
    private String bootstrap() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(registration("admin",null,null)))).andExpect(status().isCreated());
        return login("admin",PASSWORD);
    }
    private void createMember(String token,String username,String role) throws Exception {
        mvc.perform(post("/api/auth/register").header("Authorization",bearer(token)).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(registration(username,role,null)))).andExpect(status().isCreated());
    }
    private Map<String,Object> registration(String name,String role,String companyId) {
        Map<String,Object> body=new LinkedHashMap<>();body.put("username",name);body.put("email",name+"@example.test");
        body.put("password",PASSWORD);body.put("fullName",name+" Example");body.put("companyName","Test Company");
        body.put("role",role);body.put("companyId",companyId);return body;
    }
    private String login(String username,String password) throws Exception {
        MvcResult result=expectLoginStatus(username,password,200);return json.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
    private MvcResult expectLoginStatus(String username,String password,int expected) throws Exception {
        Map<String,String> body=new LinkedHashMap<>();body.put("username",username);body.put("password",password);
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
            .andExpect(status().is(expected)).andReturn();
    }
    private String forgot(String email) throws Exception {
        return mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Collections.singletonMap("email",email))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
    private String mailToken(String recipient) throws Exception {
        AuthMailOutbox mail=outbox.findAll().stream().filter(m -> m.getRecipient().equals(recipient)).findFirst().get();
        JsonNode payload=json.readTree(cipher.decrypt(mail.getEncryptedPayload()));
        Matcher match=Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(payload.get("body").asText());
        assertThat(match.find()).isTrue();return match.group(1);
    }
    private void reset(String token,String password,boolean invitation,int expected) throws Exception {
        Map<String,String> body=new LinkedHashMap<>();body.put("token",token);body.put("newPassword",password);
        mvc.perform(post(invitation?"/api/auth/invitations/accept":"/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body))).andExpect(status().is(expected));
    }
    private String bearer(String token) { return "Bearer "+token; }
}
