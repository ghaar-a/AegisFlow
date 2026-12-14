package com.aegisflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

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
    void requestWithoutTokenReturnsSanitizedUnauthorizedProblem() throws Exception {
        EntityExchangeResult<String> result = restClient.get()
                .uri("/test/security/authenticated")
                .exchange()
                .expectBody(String.class)
                .returnResult();

        assertThat(result.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);

        JsonNode problem = jsonMapper.readTree(result.getResponseBody());

        assertThat(problem.path("type").asString())
                .isEqualTo("urn:aegisflow:problem:authentication-required");
        assertThat(problem.path("status").asInt()).isEqualTo(401);
        assertThat(problem.path("detail").asString())
                .isEqualTo("Valid authentication credentials are required.");
    }

    @Test
    void invalidTokenReturnsSanitizedUnauthorizedProblem() throws Exception {
        EntityExchangeResult<String> result = authenticatedGet(
                "/test/security/authenticated",
                "invalid-token"
        );

        assertThat(result.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);

        JsonNode problem = jsonMapper.readTree(result.getResponseBody());

        assertThat(problem.path("type").asString())
                .isEqualTo("urn:aegisflow:problem:authentication-required");
        assertThat(problem.path("detail").asString())
                .doesNotContain("Sensitive decoder detail");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "admin-token",
            "analyst-token",
            "developer-token",
            "auditor-token"
    })
    void allSupportedRolesCanAuthenticate(String token) {
        EntityExchangeResult<String> result = authenticatedGet(
                "/test/security/authenticated",
                token
        );

        assertThat(result.getStatus()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void adminCanAccessAdminOnlyOperation() {
        EntityExchangeResult<String> result = authenticatedGet(
                "/test/security/admin",
                "admin-token"
        );

        assertThat(result.getStatus()).isEqualTo(HttpStatus.OK);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "analyst-token",
            "developer-token",
            "auditor-token"
    })
    void nonAdminRolesCannotAccessAdminOnlyOperation(String token)
            throws Exception {

        EntityExchangeResult<String> result = authenticatedGet(
                "/test/security/admin",
                token
        );

        assertThat(result.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);

        JsonNode problem = jsonMapper.readTree(result.getResponseBody());

        assertThat(problem.path("type").asString())
                .isEqualTo("urn:aegisflow:problem:access-denied");
        assertThat(problem.path("status").asInt()).isEqualTo(403);
        assertThat(problem.path("detail").asString())
                .isEqualTo("You do not have permission to access this resource.");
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
    }
}