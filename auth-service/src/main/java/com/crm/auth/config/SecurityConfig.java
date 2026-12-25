package com.crm.auth.config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
@Configuration @EnableWebSecurity @EnableGlobalMethodSecurity(prePostEnabled = true)
public class SecurityConfig {
    @Bean public JwtAuthenticationFilter jwtAuthenticationFilter() { return new JwtAuthenticationFilter(); }
    @Bean public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
    @Bean public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf().disable().sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            .and().authorizeRequests()
            .antMatchers("/api/auth/internal/authorization","/api/v1/auth/internal/authorization","/api/auth/internal/delegations","/api/v1/auth/internal/delegations").hasRole("SERVICE")
            .antMatchers("/api/auth/register", "/api/auth/login", "/api/auth/bootstrap",
                "/api/auth/forgot-password", "/api/auth/reset-password", "/api/auth/invitations/accept",
                "/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/bootstrap",
                "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password", "/api/v1/auth/invitations/accept").permitAll()
            .anyRequest().authenticated().and().exceptionHandling()
            .authenticationEntryPoint((request, response, exception) -> {
                response.setStatus(401); response.setContentType("application/json");
                response.getWriter().write("{\"status\":401,\"message\":\"Please sign in to continue.\"}");
            })
            .accessDeniedHandler((request, response, exception) -> {
                response.setStatus(403); response.setContentType("application/json");
                response.getWriter().write("{\"status\":403,\"message\":\"You do not have permission for this action.\"}");
            });
        http.addFilterBefore(jwtAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class); return http.build();
    }
}
