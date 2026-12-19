
package com.aegisflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.BadJwtException;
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
        SecurityAuthorizationIntegrationTest.TestEndpoints.class
})
class SecurityAuthorizationIntegrationTest {

    private static final Map<String, String> TOKENS = Map.of(
            "admin-token", "ADMIN",
            "analyst-token", "SECURITY_ANALYST",
            "developer-token", "DEVELOPER",
            "auditor-token", "AUDITOR"
    );

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void configureJwtDecoder() {
        when(jwtDecoder.decode(anyString())).thenAnswer(invocation -> {
            String token = invocation.getArgument(0);

            if ("invalid-token".equals(token)) {
                throw new BadJwtException("Sensitive decoder detail");
            }

            String role = TOKENS.get(token);

            if (role == null) {
                throw new BadJwtException("Unknown test token");
            }

            Instant now = Instant.now();

            return Jwt.withTokenValue(token)
                    .header("alg", "none")
                    .subject("integration-test-user")
                    .claim("realm_access", Map.of(
                            "roles",
                            List.of(role)
                    ))
                    .issuedAt(now.minusSeconds(60))
                    .expiresAt(now.plusSeconds(300))
                    .build();
        });
    }

    @Test
    void requestWithoutTokenReturnsSanitizedUnauthorizedProblem()
            throws Exception {

        EntityExchangeResult<String> result = restClient.get()
                .uri("/test/security/authenticated")
                .exchange()
                .expectBody(String.class)
                .returnResult();

        assertThat(result.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(result.getResponseHeaders().getFirst(
                HttpHeaders.WWW_AUTHENTICATE
        )).isEqualTo("Bearer");

        JsonNode problem = jsonMapper.readTree(result.getResponseBody());

        assertThat(problem.path("type").asString())
                .isEqualTo("urn:aegisflow:problem:authentication-required");
        assertThat(problem.path("status").asInt()).isEqualTo(401);
        assertThat(problem.path("detail").asString())
                .isEqualTo("Valid authentication credentials are required.");
    }

    @Test
    void invalidTokenReturnsSanitizedUnauthorizedProblem()
            throws Exception {

        EntityExchangeResult<String> result = authenticatedGet(
                "/test/security/authenticated",
                "invalid-token"
        );

        assertThat(result.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(result.getResponseHeaders().getFirst(
                HttpHeaders.WWW_AUTHENTICATE
        )).isEqualTo("Bearer");

        JsonNode problem = jsonMapper.readTree(result.getResponseBody());

        assertThat(problem.path("type").asString())
                .isEqualTo("urn:aegisflow:problem:authentication-required");
        assertThat(problem.path("detail").asString())
                .isEqualTo("Valid authentication credentials are required.");
        assertThat(result.getResponseBody())
                .doesNotContain("Sensitive decoder detail");
    }

    @ParameterizedTest
    @MethodSource("supportedRoleTokens")
    void allSupportedRolesCanAuthenticate(String token) {
        EntityExchangeResult<String> result = authenticatedGet(
                "/test/security/authenticated",
                token
        );

        assertThat(result.getStatus()).isEqualTo(HttpStatus.OK);
    }

    @ParameterizedTest
    @MethodSource("roleAuthorizationCases")
    void eachRoleCanAccessOnlyItsAssignedTestEndpoint(
            String token,
            String endpoint,
            HttpStatus expectedStatus) {

        EntityExchangeResult<String> result = authenticatedGet(
                endpoint,
                token
        );

        assertThat(result.getStatus()).isEqualTo(expectedStatus);
    }

    static Stream<String> supportedRoleTokens() {
        return TOKENS.keySet().stream();
    }

    static Stream<Arguments> roleAuthorizationCases() {
        Map<String, String> roleEndpoints = Map.of(
                "ADMIN", "/test/security/admin",
                "SECURITY_ANALYST", "/test/security/analyst",
                "DEVELOPER", "/test/security/developer",
                "AUDITOR", "/test/security/auditor"
        );

        return TOKENS.entrySet().stream()
                .flatMap(tokenEntry -> roleEndpoints.entrySet().stream()
                        .map(endpointEntry -> Arguments.of(
                                tokenEntry.getKey(),
                                endpointEntry.getValue(),
                                tokenEntry.getValue().equals(
                                        endpointEntry.getKey()
                                )
                                        ? HttpStatus.OK
                                        : HttpStatus.FORBIDDEN
                        )));
    }

    private EntityExchangeResult<String> authenticatedGet(
            String path,
            String token) {

        return restClient.get()
                .uri(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectBody(String.class)
                .returnResult();
    }

    @RestController
    static class TestEndpoints {

        @GetMapping("/test/security/authenticated")
        @PreAuthorize("""
                hasAnyRole(
                    'ADMIN',
                    'SECURITY_ANALYST',
                    'DEVELOPER',
                    'AUDITOR'
                )
                """)
        String authenticated() {
            return "authenticated";
        }

        @GetMapping("/test/security/admin")
        @PreAuthorize("hasRole('ADMIN')")
        String admin() {
            return "admin";
        }

        @GetMapping("/test/security/analyst")
        @PreAuthorize("hasRole('SECURITY_ANALYST')")
        String analyst() {
            return "analyst";
        }

        @GetMapping("/test/security/developer")
        @PreAuthorize("hasRole('DEVELOPER')")
        String developer() {
            return "developer";
        }

        @GetMapping("/test/security/auditor")
        @PreAuthorize("hasRole('AUDITOR')")
        String auditor() {
            return "auditor";
        }
    }
}
