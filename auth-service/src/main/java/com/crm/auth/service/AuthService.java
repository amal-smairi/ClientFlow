package com.crm.auth.service;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.crm.auth.config.JwtTokenProvider;
import com.crm.auth.dto.*;
import com.crm.auth.entity.Role;
import com.crm.auth.entity.User;
import com.crm.auth.exception.AuthApiException;
import com.crm.auth.repository.*;
import com.crm.auth.security.UserPrincipal;
@Service @Transactional
public class AuthService {
    @Autowired private AuthenticationManager authenticationManager;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private PermissionRepository permissions;
    @Autowired private AuthBootstrapGuardRepository bootstrap;
    @Autowired private PasswordEncoder passwords;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private AccessResolver access;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

    public boolean registrationOpen() { return users.count()==0; }

    public String register(RegisterRequest request) {
        bootstrap.lockBootstrap().orElseThrow(() -> new IllegalStateException("Auth bootstrap migration is missing"));
        String companyId;
        String companyName;
        String requestedRole;
        if (users.count()==0) {
            companyId=UUID.randomUUID().toString(); companyName=request.getCompanyName();
            requestedRole="ROLE_ADMIN";
        } else {
            Authentication authentication=SecurityContextHolder.getContext().getAuthentication();
            if (authentication==null || authentication instanceof AnonymousAuthenticationToken) {
                throw new AuthApiException(HttpStatus.FORBIDDEN,"Registration is closed. Ask your administrator for an invitation.");
            }
            User admin=requireAdmin(); companyId=admin.getCompanyId(); companyName=admin.getCompanyName();
            if (request.getCompanyId()!=null && !companyId.equals(request.getCompanyId())) forbidden();
            requestedRole=request.getRole()==null?"ROLE_USER":request.getRole();
        }
        createUser(request.getUsername(),request.getEmail(),request.getPassword(),request.getFullName(),
            request.getPhone(),companyName,companyId,requestedRole,true);
        return "User registered successfully!";
    }

    public User createUser(String username,String email,String password,String fullName,String phone,
            String companyName,String companyId,String roleName,boolean enabled) {
        String cleanUsername=username==null?"":username.trim();
        String cleanEmail=email==null?"":email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsernameIgnoreCase(cleanUsername) || users.existsByEmailIgnoreCase(cleanEmail)) {
            throw new AuthApiException(HttpStatus.CONFLICT,"The username or email is already in use.");
        }
        PasswordRecoveryService.validatePassword(password);
        User user=new User(); user.setUsername(cleanUsername);user.setEmail(cleanEmail);
        user.setPassword(passwords.encode(password));user.setFullName(fullName);user.setPhone(phone);
        user.setCompanyId(companyId);user.setCompanyName(companyName);user.setEnabled(enabled);
        user.setRoles(Collections.singleton(role(roleName)));return users.save(user);
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication=authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
            request.getUsername().trim(),request.getPassword()));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        UserPrincipal principal=(UserPrincipal) authentication.getPrincipal();
        User user=users.findById(principal.getId()).orElseThrow(() -> new AuthApiException(HttpStatus.UNAUTHORIZED,"Invalid credentials"));
        // Login activity must not change the optimistic version of security/profile data.
        java.sql.Timestamp now=java.sql.Timestamp.valueOf(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
        Object[] context={principal.getId(),principal.getCompanyId(),principal.getTokenVersion()};
        int changed=jdbc.update("UPDATE users SET last_login_at=CASE WHEN last_login_at IS NULL OR last_login_at<? THEN ? ELSE last_login_at END WHERE id=? AND company_id=? AND enabled=TRUE AND is_deleted=FALSE AND token_version=?",now,now,context[0],context[1],context[2]);
        // Drivers configured to return changed rather than matched rows may return zero
        // for a simultaneous timestamp. A locking read still rejects fresh revocation.
        if(changed==0&&jdbc.queryForList("SELECT id FROM users WHERE id=? AND company_id=? AND enabled=TRUE AND is_deleted=FALSE AND token_version=? FOR UPDATE",Long.class,context).isEmpty())throw new AuthApiException(HttpStatus.UNAUTHORIZED,"Invalid credentials");
        return new AuthResponse(tokens.generateToken(authentication),user.getId(),user.getUsername(),user.getEmail(),
            user.getFullName(),user.getCompanyName(),user.getCompanyId(),getRoles(user),principal.getPermissions());
    }
    public List<String> getRoles(User user) {
        return user.getRoles().stream().map(r -> r.getName().name()).sorted().collect(Collectors.toList());
    }
    private UserDTO dto(User user) {
        UserDTO result = new UserDTO(user.getId(),user.getUsername(),user.getEmail(),user.getFullName(),user.getPhone(),
            user.getCompanyName(),user.getCompanyId(),getRoles(user),user.isEnabled()&&!user.isDeleted(),
            access.permissions(user));
        result.setDirectPermissions(user.getPermissions().stream().map(p -> p.getName()).collect(Collectors.toSet()));
        result.setProfileId(user.getProfileId());result.setOrganizationRoleId(user.getOrganizationRoleId());return result;
    }
    public List<UserDTO> getAllUsers() { return directory(currentUser().getCompanyId()); }
    public List<UserDTO> getUsersByCompanyId(String companyId) {
        if (!currentUser().getCompanyId().equals(companyId)) forbidden();return directory(companyId);
    }
    private List<UserDTO> directory(String companyId) {
        return users.findByCompanyId(companyId).stream().filter(u -> !u.isDeleted()).map(this::dto).collect(Collectors.toList());
    }
    public void updateUserRole(Long userId,String roleName) {
        bootstrap.lockBootstrap();
        User admin=requireAdmin();User target=target(userId,admin.getCompanyId());Role role=role(roleName);
        if (isAdmin(target) && role.getName()!=Role.RoleName.ROLE_ADMIN) protectLastAdmin(target);
        target.setRoles(Collections.singleton(role));revokeSessions(target);users.save(target);
    }
    public void grantPermission(Long userId,String permissionName) {
        User admin=requireAdmin();User target=target(userId,admin.getCompanyId());
        com.crm.auth.entity.Permission permission=permissions.findByName(permissionName)
            .orElseThrow(() -> new AuthApiException(HttpStatus.BAD_REQUEST,"Unknown permission"));
        java.util.Set<com.crm.auth.entity.Permission> set=new java.util.HashSet<>(target.getPermissions());
        set.add(permission);target.setPermissions(set);revokeSessions(target);users.save(target);
    }
    public void revokePermission(Long userId,String permissionName) {
        User admin=requireAdmin();User target=target(userId,admin.getCompanyId());
        java.util.Set<com.crm.auth.entity.Permission> set=new java.util.HashSet<>(target.getPermissions());
        set.removeIf(p -> p.getName().equals(permissionName));target.setPermissions(set);revokeSessions(target);users.save(target);
    }
    public void updateUserProfile(Long userId,UpdateProfileRequest request) {
        User caller=currentUser();User target=target(userId,caller.getCompanyId());
        if (!caller.getId().equals(userId) && !isAdmin(caller)) forbidden();
        if(request.getFullName()!=null)target.setFullName(request.getFullName().trim());
        if(request.getPhone()!=null)target.setPhone(request.getPhone().trim());users.save(target);
    }
    public void updateUserEnabled(Long userId,boolean enabled) {
        bootstrap.lockBootstrap();
        User admin=requireAdmin();User target=target(userId,admin.getCompanyId());
        if(!enabled && isAdmin(target))protectLastAdmin(target);
        target.setEnabled(enabled);revokeSessions(target);users.save(target);
    }
    public UserDTO getCurrentUser(String username) {
        User user=users.findByUsernameOrEmail(username,username)
            .orElseThrow(() -> new AuthApiException(HttpStatus.UNAUTHORIZED,"Please sign in again"));
        if(!user.isEnabled()||user.isDeleted())throw new AuthApiException(HttpStatus.UNAUTHORIZED,"Please sign in again");
        UserDTO result=dto(user);access.enrich(user,result);return result;
    }
    public void logout() { User user=currentUser();revokeSessions(user);users.save(user); }
    public User currentUser() {
        Authentication authentication=SecurityContextHolder.getContext().getAuthentication();
        if(authentication==null || !authentication.isAuthenticated() || authentication instanceof AnonymousAuthenticationToken)
            throw new AuthApiException(HttpStatus.UNAUTHORIZED,"Please sign in to continue");
        User user=users.findByUsernameOrEmail(authentication.getName(),authentication.getName())
            .orElseThrow(() -> new AuthApiException(HttpStatus.UNAUTHORIZED,"Please sign in again"));
        if(!user.isEnabled()||user.isDeleted())throw new AuthApiException(HttpStatus.UNAUTHORIZED,"Please sign in again");
        return user;
    }
    public User requireAdmin() { User user=currentUser();if(!isAdmin(user))forbidden();return user; }
    private boolean isAdmin(User user) { return user.getRoles().stream().anyMatch(r -> r.getName()==Role.RoleName.ROLE_ADMIN); }
    private User target(Long id,String companyId) {
        User user=users.findById(id).orElseThrow(() -> new AuthApiException(HttpStatus.NOT_FOUND,"User not found"));
        if(!companyId.equals(user.getCompanyId()) || user.isDeleted())
            throw new AuthApiException(HttpStatus.NOT_FOUND,"User not found");
        return user;
    }
    private Role role(String name) {
        if(name==null)throw new AuthApiException(HttpStatus.BAD_REQUEST,"Role is required");
        try { return roles.findByName(Role.RoleName.valueOf(name))
            .orElseThrow(() -> new AuthApiException(HttpStatus.BAD_REQUEST,"Unknown role"));
        } catch(IllegalArgumentException ex) { throw new AuthApiException(HttpStatus.BAD_REQUEST,"Unknown role"); }
    }
    private void protectLastAdmin(User target) {
        long others=users.findByCompanyId(target.getCompanyId()).stream().filter(u -> !u.getId().equals(target.getId()))
            .filter(u -> u.isEnabled()&&!u.isDeleted()&&isAdmin(u)).count();
        if(others==0)throw new AuthApiException(HttpStatus.CONFLICT,"Keep at least one enabled administrator.");
    }
    public static void revokeSessions(User user) { user.setTokenVersion(user.getTokenVersion()+1); }
    private void forbidden() { throw new AuthApiException(HttpStatus.FORBIDDEN,"You do not have permission for this action."); }
}
