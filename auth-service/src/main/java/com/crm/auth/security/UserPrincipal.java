package com.crm.auth.security;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import com.crm.auth.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
public final class UserPrincipal implements UserDetails {
    private static final long serialVersionUID = 1L;
    private final Long id;
    private final String username;
    private final String companyId;
    @JsonIgnore private final String password;
    private final boolean enabled;
    private final long tokenVersion;
    private final Set<String> roles;
    private final Set<String> permissions;
    private UserPrincipal(User user, Set<String> roles, Set<String> permissions) {
        id = user.getId(); username = user.getUsername(); password = user.getPassword();
        companyId = user.getCompanyId(); enabled = user.isEnabled() && !user.isDeleted() && user.getCompanyId()!=null && !user.getCompanyId().trim().isEmpty();
        tokenVersion = user.getTokenVersion();
        this.roles = Collections.unmodifiableSet(new HashSet<>(roles));
        this.permissions = Collections.unmodifiableSet(new HashSet<>(permissions));
    }
    public static UserPrincipal create(User user) {
        Set<String> roles = user.getRoles().stream().map(r -> r.getName().name()).collect(Collectors.toSet());
        Set<String> permissions = new HashSet<>();
        user.getRoles().forEach(r -> r.getPermissions().forEach(p -> permissions.add(p.getName())));
        user.getPermissions().forEach(p -> permissions.add(p.getName()));
        return new UserPrincipal(user, roles, permissions);
    }
    public static UserPrincipal create(User user,Set<String> effectivePermissions) {
        Set<String> roles=user.getRoles().stream().map(r->r.getName().name()).collect(Collectors.toSet());
        return new UserPrincipal(user,roles,effectivePermissions);
    }
    public Long getId() { return id; }
    public String getCompanyId() { return companyId; }
    public long getTokenVersion() { return tokenVersion; }
    public Set<String> getRoles() { return new HashSet<>(roles); }
    public Set<String> getPermissions() { return new HashSet<>(permissions); }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        Set<String> names = new HashSet<>(roles); names.addAll(permissions);
        Collection<GrantedAuthority> result = new ArrayList<>();
        names.forEach(n -> result.add(new SimpleGrantedAuthority(n))); return result;
    }
    @Override public String getUsername() { return username; }
    @Override public String getPassword() { return password; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return enabled; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return enabled; }
}
