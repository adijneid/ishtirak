package org.example.ishtirak.server.security;

import org.example.ishtirak.server.auth.AuthService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security configuration of the server.
 * <ul>
 *   <li>Stateless: no HTTP session and no CSRF token; every request proves itself with its JWT.</li>
 *   <li>Authentication: JwtAuthenticationFilter (REST) and GrpcAuthInterceptor (gRPC) put the caller
 *       in the security context.</li>
 *   <li>Authorization: URL rules here (who must be logged in) and role rules next to the code with
 *       {@code @PreAuthorize("hasRole('ADMIN')")} on controllers and gRPC services.</li>
 *   <li>Passwords: BCrypt hashes only.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    /** Features that only the administrator uses, whatever the HTTP method. */
    private static final String[] ADMIN_AREAS = {
            "/api/users/**", "/api/tariffs/**", "/api/billing/**", "/api/reports/**", "/api/subscriptions/**",
            "/api/audit/**"};
    /** Features a collector may read but only the administrator may change. */
    private static final String[] ADMIN_CHANGES = {"/api/zones/**", "/api/subscribers/**"};

    /**
     * @return the BCrypt encoder used to hash new passwords and to check a password at login
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * The filter chain of the REST API.
     *
     * @param http        builder given by Spring Security
     * @param authService verifies tokens for the JWT filter
     * @param errors      writes the 401 and 403 answers of the chain
     * @return the configured chain
     * @throws Exception if the chain cannot be built
     */
    @Bean
    public SecurityFilterChain apiSecurity(HttpSecurity http, AuthService authService, SecurityErrors errors)
            throws Exception {
        http
                // a REST API called with a bearer token: no cookie, so nothing for CSRF to protect
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        // First barrier for the administrator's services: a collector is refused here,
                        // before the request body is read or validated. @PreAuthorize on the controller
                        // methods states the same rule next to the code (and is the rule for gRPC).
                        .requestMatchers(ADMIN_AREAS).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, ADMIN_CHANGES).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, ADMIN_CHANGES).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, ADMIN_CHANGES).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, ADMIN_CHANGES).hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/invoices/*/void").hasRole("ADMIN")
                        .requestMatchers("/api/**").authenticated()
                        // everything else is not an API service (error page, API documentation)
                        .anyRequest().permitAll())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(errors::unauthenticated)
                        .accessDeniedHandler(errors::denied))
                .addFilterBefore(new JwtAuthenticationFilter(authService, errors),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * Logging in is done by AuthService (POST /api/auth/login), not by a Spring Security login form,
     * so no username/password authentication goes through the framework. Declaring this manager also
     * stops Spring Boot from creating its default in-memory user with a generated password.
     *
     * @return a manager that refuses every authentication attempt
     */
    @Bean
    public AuthenticationManager authenticationManager() {
        return authentication -> {
            throw new AuthenticationServiceException("Log in with POST /api/auth/login");
        };
    }
}
