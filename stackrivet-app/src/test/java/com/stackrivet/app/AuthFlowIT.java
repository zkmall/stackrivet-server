package com.stackrivet.app;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end smoke for the auth flow:
 *   1) POST /api/v1/auth/login with seed admin credentials → 200 + access token
 *   2) GET  /api/v1/me with the bearer token → 200 + user + permissions + menus
 *   3) POST /api/v1/auth/login with bad password → 401
 *   4) GET  /api/v1/me without token → 401
 *
 * Dormant by default — JUnit 5 skips the class unless
 * {@code -Dstackrivet.it.enabled=true} is passed. The CI matrix passes
 * the flag plus {@code -Dstackrivet.it.profile=ci-mysql} or
 * {@code …=ci-postgres}; a developer's local run picks up
 * {@code aliyun} via {@link ProfilesFromSystemProperty}'s default.
 *
 *   mvn -pl stackrivet-app test -Dtest=AuthFlowIT \
 *       -Dstackrivet.it.enabled=true \
 *       -Dstackrivet.it.profile=aliyun
 *
 * Owned by openspec/changes/ci-cross-db-test-run/ (review §3.5 closure).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles(resolver = ProfilesFromSystemProperty.class)
@EnabledIfSystemProperty(named = "stackrivet.it.enabled", matches = "true")
class AuthFlowIT {

    @LocalServerPort int port;
    @Autowired ObjectMapper objectMapper;

    private RestClient http() {
        return RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
    }

    @Test
    void seed_admin_can_login_and_call_me() throws Exception {
        // 1. login
        ResponseEntity<String> loginResp = http().post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", "admin", "password", "stackrivet2026"))
                .retrieve()
                .toEntity(String.class);
        assertEquals(HttpStatus.OK, loginResp.getStatusCode(), "login must return 200");

        JsonNode body = objectMapper.readTree(loginResp.getBody());
        assertEquals("0", body.get("code").asText(), "R.code must be 0");
        JsonNode data = body.get("data");
        String accessToken = data.get("accessToken").asText();
        long expiresIn = data.get("expiresIn").asLong();
        assertNotNull(accessToken);
        assertTrue(accessToken.split("\\.").length == 3, "access token must be a 3-part JWT");
        assertTrue(expiresIn > 0);
        assertEquals("Bearer", data.get("tokenType").asText());
        assertEquals("admin", data.get("user").get("username").asText());
        assertTrue(data.get("permissions").isArray());
        assertTrue(data.get("permissions").size() > 0, "seed admin must have at least one permission");
        assertTrue(data.get("menus").isArray());
        assertTrue(data.get("menus").size() > 0, "seed admin must see at least one menu");

        System.out.printf("[AuthFlowIT] login OK · jwt len=%d · expiresIn=%ds · permissions=%d · menus=%d%n",
                accessToken.length(), expiresIn, data.get("permissions").size(), data.get("menus").size());

        // 2. /me with bearer
        ResponseEntity<String> meResp = http().get()
                .uri("/api/v1/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .toEntity(String.class);
        assertEquals(HttpStatus.OK, meResp.getStatusCode());
        JsonNode meBody = objectMapper.readTree(meResp.getBody());
        assertEquals("0", meBody.get("code").asText());
        assertEquals("admin", meBody.get("data").get("user").get("username").asText());
        System.out.println("[AuthFlowIT] /me OK with bearer token");
    }

    @Test
    void bad_password_returns_401() {
        try {
            http().post()
                    .uri("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("username", "admin", "password", "wrong-password"))
                    .retrieve()
                    .toBodilessEntity();
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode(),
                    "bad credentials must surface as 401 (mapped from BadCredentialsException)");
            System.out.println("[AuthFlowIT] bad password → 401 as expected");
            return;
        }
        org.junit.jupiter.api.Assertions.fail("Expected 401 for bad password");
    }

    @Test
    void me_without_token_returns_401() {
        try {
            http().get().uri("/api/v1/me").retrieve().toBodilessEntity();
        } catch (org.springframework.web.client.HttpClientErrorException ex) {
            assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
            System.out.println("[AuthFlowIT] /me without token → 401 as expected");
            return;
        }
        org.junit.jupiter.api.Assertions.fail("Expected 401 for missing token");
    }
}
