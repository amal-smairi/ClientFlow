package com.crm.auth.controller;
import java.security.Principal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.crm.auth.dto.*;
import com.crm.auth.service.AuthService;
import com.crm.auth.service.PasswordRecoveryService;
@RestController @RequestMapping({"/api/auth","/api/v1/auth"})
public class AuthController {
    @Autowired private AuthService auth;
    @Autowired private PasswordRecoveryService recovery;
    @GetMapping("/bootstrap") public Map<String,Boolean> bootstrap() {
        return Collections.singletonMap("registrationOpen",auth.registrationOpen());
    }
    @PostMapping("/register") public ResponseEntity<Map<String,String>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Collections.singletonMap("message",auth.register(request)));
    }
    @PostMapping("/login") public AuthResponse login(@Valid @RequestBody LoginRequest request) { return auth.login(request); }
    @GetMapping("/users") public List<UserDTO> users() { return auth.getAllUsers(); }
    @GetMapping("/users/company/{companyId}") public List<UserDTO> usersByCompany(@PathVariable String companyId) {
        return auth.getUsersByCompanyId(companyId);
    }
    @GetMapping("/me") public UserDTO me(Principal principal) { return auth.getCurrentUser(principal.getName()); }
    @PutMapping("/users/{id}") public Map<String,String> profile(@PathVariable Long id,@Valid @RequestBody UpdateProfileRequest request) {
        auth.updateUserProfile(id,request);return message("User profile updated successfully!");
    }
    @PutMapping("/users/{id}/role") public Map<String,String> role(@PathVariable Long id,@RequestBody Map<String,String> body) {
        auth.updateUserRole(id,body.get("role"));return message("User role updated successfully!");
    }
    @PutMapping("/users/{id}/permissions") public Map<String,String> grant(@PathVariable Long id,@RequestBody Map<String,String> body) {
        auth.grantPermission(id,body.get("permission"));return message("Permission granted successfully!");
    }
    @DeleteMapping("/users/{id}/permissions") public Map<String,String> revoke(@PathVariable Long id,@RequestBody Map<String,String> body) {
        auth.revokePermission(id,body.get("permission"));return message("Permission revoked successfully!");
    }
    @PutMapping("/users/{id}/enabled") public Map<String,String> enabled(@PathVariable Long id,@RequestBody Map<String,Boolean> body) {
        if(!body.containsKey("enabled"))throw new com.crm.auth.exception.AuthApiException(HttpStatus.BAD_REQUEST,"enabled is required");
        auth.updateUserEnabled(id,Boolean.TRUE.equals(body.get("enabled")));return message("User status updated.");
    }
    @PostMapping("/logout") public Map<String,String> logout() { auth.logout();return message("Signed out."); }
    @PostMapping("/forgot-password") public Map<String,String> forgot(@Valid @RequestBody ForgotPasswordRequest request) {
        recovery.requestReset(request.getEmail());return message("If an account exists, a password reset link will be sent.");
    }
    @PostMapping("/reset-password") public Map<String,String> reset(@Valid @RequestBody ResetPasswordRequest request) {
        recovery.completeReset(request.getToken(),request.getNewPassword(),false);return message("Password reset successfully. Please sign in.");
    }
    @PostMapping("/invitations") public ResponseEntity<Map<String,String>> invite(@Valid @RequestBody InvitationRequest request) {
        recovery.invite(request);return ResponseEntity.status(HttpStatus.CREATED).body(message("Invitation queued for delivery."));
    }
    @PostMapping("/invitations/accept") public Map<String,String> accept(@Valid @RequestBody ResetPasswordRequest request) {
        recovery.completeReset(request.getToken(),request.getNewPassword(),true);return message("Invitation accepted. Please sign in.");
    }
    @GetMapping("/mail-status") public Map<String,Object> mailStatus() { auth.requireAdmin();return recovery.deliveryStatus(); }
    private Map<String,String> message(String text) { return Collections.singletonMap("message",text); }
}
