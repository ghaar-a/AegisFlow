
package com.aegisflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
        TestcontainersConfiguration.class,
        SecurityAuthorizationIntegrationTest.TestEndpoints.class
})
@EnabledIfEnvironmentVariable(
        named = "AEGISFLOW_TEST_JWT_FILE",
        matches = ".+"
)
class KeycloakJwtDecoderIntegrationTest {

    private static final String EXPECTED_ISSUER =
            "http://localhost:8081/realms/aegisflow";

    private static final String EXPECTED_AUDIENCE =
            "aegisflow-api";

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private RestTestClient restClient;

    @Test
    void decodesRealKeycloakTokenAndValidatesClaims() throws Exception {
        String token = readAccessToken();

        Jwt jwt = jwtDecoder.decode(token);

        assertThat(jwt.getClaimAsString("iss"))
                .isEqualTo(EXPECTED_ISSUER);

        assertThat(jwt.getAudience())
                .contains(EXPECTED_AUDIENCE);

        assertThat(jwt.getExpiresAt())
                .isNotNull()
                .isAfter(Instant.now());

        assertThat(jwt.getIssuedAt())
                .isNotNull()
                .isBeforeOrEqualTo(Instant.now());

        assertThat(jwt.getSubject())
                .isNotBlank();

        Map<String, Object> realmAccess =
                jwt.getClaimAsMap("realm_access");

        assertThat(realmAccess)
                .isNotNull();

        Object rolesClaim = realmAccess.get("roles");

        assertThat(rolesClaim)
                .isInstanceOf(List.class);

        List<String> roles = ((List<?>) rolesClaim)
                .stream()
                .map(String::valueOf)
                .toList();

        assertThat(roles)
                .contains("ADMIN");
    }

    @Test
    void realKeycloakTokenAuthenticatesAndAuthorizesAdmin()
            throws Exception {

        String token = readAccessToken();

        EntityExchangeResult<String> authenticatedResult =
                restClient.get()
                        .uri("/test/security/authenticated")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
                        .exchange()
                        .expectBody(String.class)
                        .returnResult();

        assertThat(authenticatedResult.getStatus())
                .isEqualTo(HttpStatus.OK);

        EntityExchangeResult<String> adminResult =
                restClient.get()
                        .uri("/test/security/admin")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
                        .exchange()
                        .expectBody(String.class)
                        .returnResult();

        assertThat(adminResult.getStatus())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void rejectsTokenWithTamperedSignature() throws Exception {
        String token = readAccessToken();
        String tamperedToken = tamperSignature(token);

        assertThatThrownBy(() -> jwtDecoder.decode(tamperedToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tamperedSignatureReturnsUnauthorizedProblem()
            throws Exception {

        String tamperedToken = tamperSignature(readAccessToken());

        EntityExchangeResult<String> result =
                restClient.get()
                        .uri("/test/security/authenticated")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + tamperedToken
                        )
                        .exchange()
                        .expectBody(String.class)
                        .returnResult();

        assertThat(result.getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(result.getResponseBody())
                .doesNotContain("Sensitive");
    }

    @Test
    void requestWithoutTokenReturnsUnauthorized() {
        EntityExchangeResult<String> result =
                restClient.get()
                        .uri("/test/security/authenticated")
                        .exchange()
                        .expectBody(String.class)
                        .returnResult();

        assertThat(result.getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static String readAccessToken() throws Exception {
        String tokenFile = System.getenv("AEGISFLOW_TEST_JWT_FILE");

        if (tokenFile == null || tokenFile.isBlank()) {
            throw new IllegalStateException(
                    "AEGISFLOW_TEST_JWT_FILE must point to the token file."
            );
        }

        Path path = Path.of(tokenFile);

        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException(
                    "The configured JWT file does not exist."
            );
        }

        return Files.readString(path).trim();
    }

    private static String tamperSignature(String token) {
        String[] parts = token.split("\\.", -1);

        if (parts.length != 3 || parts[2].isEmpty()) {
            throw new IllegalArgumentException(
                    "Expected a compact signed JWT."
            );
        }

        char firstCharacter = parts[2].charAt(0);

        parts[2] = (firstCharacter == 'A' ? "B" : "A")
                + parts[2].substring(1);

        return String.join(".", parts);
    }
}
