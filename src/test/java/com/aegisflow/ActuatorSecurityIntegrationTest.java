package com.aegisflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
        TestcontainersConfiguration.class,
        ActuatorSecurityIntegrationTest.TestEndpoints.class
})
class ActuatorSecurityIntegrationTest {

    private static final String VALID_TOKEN =
            "actuator-integration-admin-token";

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void configureJwtDecoder() {
        when(jwtDecoder.decode(VALID_TOKEN))
                .thenReturn(validAdminJwt());
    }

    @Test
    void healthEndpointIsPublicAndDoesNotExposeComponentsOrDetails()
            throws Exception {

        EntityExchangeResult<String> result = get("/actuator/health");

        assertThat(result.getStatus()).isEqualTo(HttpStatus.OK);

        JsonNode response = jsonMapper.readTree(
                result.getResponseBody()
        );

        assertThat(response.path("status").asString())
                .isEqualTo("UP");
        assertThat(response.has("components")).isFalse();
        assertThat(response.has("details")).isFalse();
    }

    @ParameterizedTest
    @MethodSource("publicProbeEndpoints")
    void livenessAndReadinessProbesArePublic(String endpoint)
            throws Exception {

        EntityExchangeResult<String> result = get(endpoint);

        assertThat(result.getStatus()).isEqualTo(HttpStatus.OK);

        JsonNode response = jsonMapper.readTree(
                result.getResponseBody()
        );

        assertThat(response.path("status").asString())
                .isEqualTo("UP");
        assertThat(response.has("components")).isFalse();
        assertThat(response.has("details")).isFalse();
    }

    @Test
    void infoEndpointIsPublic() {
        EntityExchangeResult<String> result = get("/actuator/info");

        assertThat(result.getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void healthComponentPathsRemainUnavailableEvenForAuthenticatedUsers() {
        EntityExchangeResult<String> anonymousResult =
                get("/actuator/health/db");

        assertThat(anonymousResult.getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(anonymousResult.getResponseHeaders().getFirst(
                HttpHeaders.WWW_AUTHENTICATE
        )).isEqualTo("Bearer");

        EntityExchangeResult<String> authenticatedResult =
                authenticatedGet("/actuator/health/db");

        assertThat(authenticatedResult.getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @ParameterizedTest
    @MethodSource("nonExposedActuatorEndpoints")
    void nonExposedActuatorEndpointsRequireAuthenticationAndRemainUnavailable(
            String endpoint) {

        EntityExchangeResult<String> anonymousResult = get(endpoint);

        assertThat(anonymousResult.getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(anonymousResult.getResponseHeaders().getFirst(
                HttpHeaders.WWW_AUTHENTICATE
        )).isEqualTo("Bearer");

        EntityExchangeResult<String> authenticatedResult =
                authenticatedGet(endpoint);

        assertThat(authenticatedResult.getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void actuatorDiscoveryPageIsNotPublic() {
        EntityExchangeResult<String> result = get("/actuator");

        assertThat(result.getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void nonActuatorApplicationRoutesRemainAuthenticated() {
        EntityExchangeResult<String> anonymousResult =
                get("/test/actuator/protected");

        assertThat(anonymousResult.getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        EntityExchangeResult<String> authenticatedResult =
                authenticatedGet("/test/actuator/protected");

        assertThat(authenticatedResult.getStatus())
                .isEqualTo(HttpStatus.OK);
    }

    static Stream<String> publicProbeEndpoints() {
        return Stream.of(
                "/actuator/health/liveness",
                "/actuator/health/readiness"
        );
    }

    static Stream<String> nonExposedActuatorEndpoints() {
        return Stream.of(
                "/actuator/env",
                "/actuator/beans",
                "/actuator/metrics",
                "/actuator/configprops",
                "/actuator/flyway",
                "/actuator/loggers",
                "/actuator/heapdump"
        );
    }

    private EntityExchangeResult<String> get(String endpoint) {
        return restClient.get()
                .uri(endpoint)
                .exchange()
                .expectBody(String.class)
                .returnResult();
    }

    private EntityExchangeResult<String> authenticatedGet(
            String endpoint) {

        return restClient.get()
                .uri(endpoint)
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + VALID_TOKEN
                )
                .exchange()
                .expectBody(String.class)
                .returnResult();
    }

    private Jwt validAdminJwt() {
        Instant now = Instant.now();

        return Jwt.withTokenValue(VALID_TOKEN)
                .header("alg", "none")
                .subject("actuator-integration-user")
                .claim("realm_access", Map.of(
                        "roles",
                        List.of("ADMIN")
                ))
                .issuedAt(now.minusSeconds(60))
                .expiresAt(now.plusSeconds(300))
                .build();
    }

    @RestController
    static class TestEndpoints {

        @GetMapping("/test/actuator/protected")
        String protectedEndpoint() {
            return "protected";
        }
    }
}
