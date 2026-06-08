package com.stackrivet.security.config;

import tools.jackson.databind.ObjectMapper;
import com.stackrivet.security.jwt.JwtAuthFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.MessageSource;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Application security wiring:
 * <ul>
 *   <li>CSRF disabled (REST API; no browser-form posts).</li>
 *   <li>Stateless sessions (no JSESSIONID).</li>
 *   <li>Authentication via {@link JwtAuthFilter} (bearer-token), placed ahead of the
 *       form-login filter; method security ({@code @PreAuthorize}/{@code @PostAuthorize})
 *       is enabled app-wide.</li>
 *   <li>Public endpoints are listed in {@link #PUBLIC_PATHS}; everything else requires
 *       authentication.</li>
 * </ul>
 *
 * The default-deny posture is achieved by
 * {@code anyRequest().authenticated()} — any new endpoint without an explicit
 * permitAll() entry is protected by default.
 */
@Configuration
@ConditionalOnWebApplication
@EnableMethodSecurity(prePostEnabled = true)  // turn on @PreAuthorize / @PostAuthorize across the app
public class DefaultSecurityConfig {

    /**
     * Endpoints that must be reachable without authentication.
     * Keep this list explicit — adding a path here is an architectural decision
     * (the path leaves the default-deny perimeter).
     */
    public static final String[] PUBLIC_PATHS = {
            // Actuator is NOT listed here: it is served on a separate management port
            // (management.server.port) whose own filter chain permits it, so the
            // health/info/prometheus endpoints never reach the main application port.
            // That port must be bound to an internal network (firewall / k8s
            // NetworkPolicy), which enforces isolation instead of relying on a comment.
            // OpenAPI/Swagger are intentionally NOT listed here: /v3/api-docs and
            // /swagger-ui fall under anyRequest().authenticated(), so the API schema
            // is readable only with a bearer token, not anonymously. The endpoints
            // stay enabled (springdoc.api-docs.enabled) for authenticated callers.
            "/api/v1/auth/login",
            "/api/v1/auth/logout",
            // Local-adapter signed download loopback: authenticated by the HMAC
            // signature in the URL (validated in AssetController#localStream), not a
            // bearer header — so a browser window.open download works. The signature
            // is the credential; only this signed loopback is public, every other
            // asset endpoint stays @PreAuthorize-gated.
            "/api/v1/assets/local-stream/**",
            "/favicon.ico",
            "/error"
    };

    /**
     * Security for the separate actuator/management port (management.server.port).
     * Matched first (lowest order) and permits everything: the endpoints are isolated
     * by the port's bind address (management.server.address, loopback by default), NOT
     * by authentication — so a same-host or internal Prometheus scraper keeps working
     * without a token while the surface stays unreachable off-host until an operator
     * opens it. The main chain below never sees these requests. When
     * management.server.port is unset (single-port/test), the matcher matches nothing
     * and this chain is inert.
     */
    @Bean
    @Order(0)
    public SecurityFilterChain managementSecurityFilterChain(
            HttpSecurity http,
            @Value("${management.server.port:-1}") int managementPort) throws Exception {
        http
                .securityMatcher(request -> managementPort > 0 && request.getLocalPort() == managementPort)
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthFilter jwtAuthFilter,
                                                   MessageSource messageSource,
                                                   ObjectMapper objectMapper) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated()
                )
                // unauthenticated requests must get 401, not Spring's 6.5 default 403.
                // The entry point now writes a localized R envelope (capability api-localization)
                // instead of an empty-body 401. The forbidden-handler stays at the framework
                // default so a present-but-insufficient identity still yields 403.
                .exceptionHandling(eh -> eh.authenticationEntryPoint(
                        new LocalizedAuthenticationEntryPoint(messageSource, objectMapper)))
                // JWT in front of the form-login filter so the SecurityContext is
                // populated before any downstream authorization check runs.
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
