package com.stackrivet.security.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DefaultSecurityConfig · public-path perimeter")
class DefaultSecurityConfigTest {

    @Test
    @DisplayName("OpenAPI/Swagger paths require authentication (not in the public allow-list)")
    void apiDocsAndSwaggerAreNotPublic() {
        assertThat(DefaultSecurityConfig.PUBLIC_PATHS)
                .doesNotContain("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**");
    }

    @Test
    @DisplayName("the login perimeter stays public")
    void expectedPathsRemainPublic() {
        assertThat(DefaultSecurityConfig.PUBLIC_PATHS).contains(
                "/api/v1/auth/login",
                "/api/v1/auth/logout");
    }

    @Test
    @DisplayName("unimplemented auth endpoints are NOT pre-opened (default-deny until they ship)")
    void unimplementedAuthPathsAreNotPublic() {
        // captcha / refresh have no controller yet; they must not sit on the public
        // allow-list, so whenever they are implemented they are authenticated-by-default
        // until explicitly and deliberately opened.
        assertThat(DefaultSecurityConfig.PUBLIC_PATHS)
                .doesNotContain("/api/v1/auth/captcha", "/api/v1/auth/refresh");
    }

    @Test
    @DisplayName("actuator is not on the main port's public allow-list (served on the management port)")
    void actuatorNotPublicOnMainPort() {
        assertThat(DefaultSecurityConfig.PUBLIC_PATHS)
                .doesNotContain("/actuator/health", "/actuator/info", "/actuator/prometheus");
    }
}
