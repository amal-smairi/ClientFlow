package com.crm.auth.service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.crm.auth.dto.InvitationRequest;
import com.crm.auth.entity.*;
import com.crm.auth.exception.AuthApiException;
import com.crm.auth.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
@Service @Transactional
public class PasswordRecoveryService {
    private final SecureRandom random=new SecureRandom();
    @Autowired private UserRepository users;
    @Autowired private PasswordResetTokenRepository tokens;
    @Autowired private AuthMailOutboxRepository outbox;
    @Autowired private AuthBootstrapGuardRepository guard;
    @Autowired private AuthService auth;
    @Autowired private PasswordEncoder passwords;
    @Autowired private AuthPayloadCipher cipher;
    @Autowired private ObjectMapper json;
    @Autowired private ResetMailTransport transport;
    @Value("${app.public-url}") private String publicUrl;

    public void requestReset(String email) {
        guard.lockBootstrap();
        User user=users.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT)).orElse(null);
        if(user==null || !user.isEnabled() || user.isDeleted())return;
        // One queued reset per minute prevents accidental repeat submissions from flooding a mailbox.
        LocalDateTime now=now();List<PasswordResetToken> existing=tokens.findByUserIdAndUsedAtIsNull(user.getId());
        if(existing.stream().anyMatch(t -> t.getCreatedAt().isAfter(now.minusMinutes(1))))return;
        issue(user,"RESET",30);
    }
    public void invite(InvitationRequest request) {
        guard.lockBootstrap().orElseThrow(() -> new IllegalStateException("Auth bootstrap migration is missing"));
        User admin=auth.requireAdmin();String email=request.getEmail().trim().toLowerCase(Locale.ROOT);
        String local=email.substring(0,email.indexOf('@')).replaceAll("[^A-Za-z0-9_.-]","_");
        if(local.length()<3)local="user_"+local;
        if(local.length()>40)local=local.substring(0,40);
        String username=local;int n=1;
        while(users.existsByUsernameIgnoreCase(username))username=local+"_"+(n++);
        byte[] entropy=new byte[32];random.nextBytes(entropy);
        User user=auth.createUser(username,email,Base64.getUrlEncoder().withoutPadding().encodeToString(entropy),
            request.getFullName(),null,admin.getCompanyName(),admin.getCompanyId(),
            request.getRole()==null?"ROLE_USER":request.getRole(),false);
        issue(user,"INVITE",24*60);
    }
    private void issue(User user,String purpose,int minutes) {
        LocalDateTime now=now();
        tokens.findByUserIdAndUsedAtIsNull(user.getId()).forEach(t -> t.setUsedAt(now));
        byte[] entropy=new byte[32];random.nextBytes(entropy);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
        PasswordResetToken row=new PasswordResetToken();row.setTokenHash(hash(token));row.setUserId(user.getId());
        row.setPurpose(purpose);row.setCreatedAt(now);row.setExpiresAt(now.plusMinutes(minutes));tokens.save(row);
        String route="INVITE".equals(purpose)?"/accept-invitation":"/reset-password";
        Map<String,String> payload=new LinkedHashMap<>();
        payload.put("subject","INVITE".equals(purpose)?"Your CRM invitation":"Reset your CRM password");
        payload.put("body","INVITE".equals(purpose)?"You have been invited to CRM. Set your password using this single-use link:\n":"Use this single-use link to reset your CRM password:\n");
        payload.put("body",payload.get("body")+publicUrl.replaceAll("/$","")+route+"?token="+token+"\nThis link expires in "+minutes+" minutes. If you did not request it, you can ignore this email.");
        AuthMailOutbox mail=new AuthMailOutbox();mail.setRecipient(user.getEmail());mail.setCompanyId(user.getCompanyId());
        try { mail.setEncryptedPayload(cipher.encrypt(json.writeValueAsString(payload))); }
        catch(JsonProcessingException ex) { throw new IllegalStateException("Unable to prepare recovery email",ex); }
        mail.setCreatedAt(now);mail.setNextAttemptAt(now);mail.setExpiresAt(row.getExpiresAt());outbox.save(mail);
    }
    public void completeReset(String rawToken,String newPassword,boolean invitation) {
        validatePassword(newPassword);
        PasswordResetToken token=tokens.findForConsumption(hash(rawToken)).orElseThrow(this::invalidToken);
        if(token.getUsedAt()!=null || !token.getExpiresAt().isAfter(now())
                || !(invitation?"INVITE":"RESET").equals(token.getPurpose()))throw invalidToken();
        User user=users.findById(token.getUserId()).orElseThrow(this::invalidToken);
        if(user.isDeleted() || (!invitation&&!user.isEnabled()))throw invalidToken();
        user.setPassword(passwords.encode(newPassword));
        if(invitation)user.setEnabled(true);
        AuthService.revokeSessions(user);token.setUsedAt(now());users.save(user);tokens.save(token);
    }
    public Map<String,Object> deliveryStatus() {
        String companyId=auth.currentUser().getCompanyId();Map<String,Object> result=new LinkedHashMap<>();
        result.put("configured",transport.isConfigured());result.put("mode",transport.isConfigured()?"SMTP":"DISCONNECTED");
        result.put("pending",outbox.countByCompanyIdAndStatus(companyId,"PENDING"));
        result.put("sent",outbox.countByCompanyIdAndStatus(companyId,"SENT"));
        result.put("failed",outbox.countByCompanyIdAndStatus(companyId,"FAILED"));return result;
    }
    public static void validatePassword(String password) {
        if(password==null || password.length()<8 || password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new AuthApiException(HttpStatus.BAD_REQUEST,"Use a password of at least 8 characters and at most 72 UTF-8 bytes.");
    }
    private AuthApiException invalidToken() {
        return new AuthApiException(HttpStatus.BAD_REQUEST,"This link is invalid, expired, or has already been used.");
    }
    private LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
    public static String hash(String value) {
        try {
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result=new StringBuilder();for(byte b:hash)result.append(String.format(Locale.ROOT,"%02x",b));
            return result.toString();
        } catch(NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 unavailable",ex); }
    }
}
