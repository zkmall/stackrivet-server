package com.stackrivet.app;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * End-to-end smoke for the observability surface — proves the wiring that the
 * {@code stackrivet-observability} module declares actually reaches the HTTP layer
 * of the assembled boot app (SRS 可用性需求 "系统必须提供健康检查接口"; 能力表 Observability
 * = traceId/Actuator/Micrometer). The unit-level {@code TraceIdFilterTest} covers the
 * filter logic; this IT covers the runtime contract: which Actuator endpoints respond
 * and which stay behind the default-deny perimeter.
 * <p>
 * Asserts the management/application boundary defined by {@code management.server.port}
 * and {@code DefaultSecurityConfig.managementSecurityFilterChain}. Actuator lives on its
 * own port, isolated by network binding (not authentication), so the application port
 * never exposes it:
 * <ul>
 *   <li>{@code /actuator/health} on the management port → 200 + {@code status:UP}</li>
 *   <li>{@code /actuator/prometheus} on the management port → 200 + Micrometer scrape text</li>
 *   <li>{@code /actuator/info} on the management port → 200</li>
 *   <li>{@code /actuator/metrics} on the management port → 200 (reachable; the port itself is the boundary)</li>
 *   <li>{@code /actuator/health} on the application port → 401 (actuator is not served there)</li>
 * </ul>
 * <p>
 * Dormant by default — JUnit 5 skips the class unless {@code -Dstackrivet.it.enabled=true}
 * is passed, matching {@link AuthFlowIT}. Boots a full context, so it needs a reachable
 * datasource; the profile is resolved by {@link ProfilesFromSystemProperty} (default
 * {@code aliyun}, CI passes {@code ci-mysql}/{@code ci-postgres}):
 * <pre>
 *   docker compose up -d mysql
 *   mvn -pl stackrivet-app test -Dtest=ActuatorSmokeIT \
 *       -Dstackrivet.it.enabled=true -Dstackrivet.it.profile=ci-mysql
 * </pre>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.server.port=0") // give actuator its own random port for the test
@ActiveProfiles(resolver = ProfilesFromSystemProperty.class)
@EnabledIfSystemProperty(named = "stackrivet.it.enabled", matches = "true")
class ActuatorSmokeIT {

    @LocalServerPort int appPort;
    @Value("${local.management.port}") int managementPort;
    @Autowired ObjectMapper objectMapper;

    private RestClient management() {
        return RestClient.builder().baseUrl("http://127.0.0.1:" + managementPort).build();
    }

    private RestClient application() {
        return RestClient.builder().baseUrl("http://127.0.0.1:" + appPort).build();
    }

    @Test
    void health_on_management_port_reports_up() throws Exception {
        ResponseEntity<String> resp = management().get()
                .uri("/actuator/health")
                .retrieve()
                .toEntity(String.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode(), "/actuator/health must be reachable on the management port");
        JsonNode body = objectMapper.readTree(resp.getBody());
        assertEquals("UP", body.get("status").asText(), "aggregate health status must be UP");
        System.out.printf("[ActuatorSmokeIT] mgmt /actuator/health → 200 status=%s%n", body.get("status").asText());
    }

    @Test
    void prometheus_on_management_port_serves_micrometer_scrape() {
        ResponseEntity<String> resp = management().get()
                .uri("/actuator/prometheus")
                .retrieve()
                .toEntity(String.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode(), "/actuator/prometheus must be reachable on the management port");
        String body = resp.getBody();
        assertTrue(body != null && body.contains("# HELP"), "must emit Prometheus exposition format");
        assertTrue(body.contains("jvm_"), "Micrometer JVM binders must be registered");
        System.out.printf("[ActuatorSmokeIT] mgmt /actuator/prometheus → 200 · %d bytes of scrape%n", body.length());
    }

    @Test
    void info_on_management_port_is_reachable() {
        ResponseEntity<String> resp = management().get()
                .uri("/actuator/info")
                .retrieve()
                .toEntity(String.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode(), "/actuator/info must be reachable on the management port");
        System.out.println("[ActuatorSmokeIT] mgmt /actuator/info → 200");
    }

    @Test
    void metrics_on_management_port_is_reachable() {
        // The management port is isolated by network binding, not authentication, so every
        // actuator endpoint — including /metrics — answers there. The boundary is the port itself.
        ResponseEntity<String> resp = management().get()
                .uri("/actuator/metrics")
                .retrieve()
                .toEntity(String.class);

        assertEquals(HttpStatus.OK, resp.getStatusCode(), "/actuator/metrics is served on the management port");
        System.out.println("[ActuatorSmokeIT] mgmt /actuator/metrics → 200 (port is the boundary)");
    }

    @Test
    void actuator_is_not_served_on_the_application_port() {
        try {
            application().get().uri("/actuator/health").retrieve().toBodilessEntity();
        } catch (HttpClientErrorException ex) {
            assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode(),
                    "actuator is on the management port — on the app port the path falls to default-deny (401)");
            System.out.println("[ActuatorSmokeIT] app /actuator/health → 401 as expected (not served on the app port)");
            return;
        }
        fail("Expected the application port to NOT serve /actuator/health — actuator lives on the management port");
    }
}
