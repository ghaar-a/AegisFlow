
package com.aegisflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import com.sun.net.httpserver.HttpServer;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JwtDecoderAutoConfigurationIntegrationTest {

    private static final String KEY_ID = "aegisflow-test-signing-key";
    private static final String EXPECTED_AUDIENCE = "aegisflow-api";

    private static final RSAKey SIGNING_KEY;
    private static final HttpServer JWKS_SERVER;
    private static final String ISSUER;
    private static final String JWKS_URI;

    static {
        try {
            SIGNING_KEY = new RSAKeyGenerator(2048)
                    .keyID(KEY_ID)
                    .keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256)
                    .generate();

            JWKS_SERVER = HttpServer.create(
                    new InetSocketAddress("127.0.0.1", 0),
                    0
            );

            String baseUrl = "http://127.0.0.1:"
                    + JWKS_SERVER.getAddress().getPort();

            ISSUER = baseUrl + "/issuer";
            JWKS_URI = baseUrl + "/jwks";

            byte[] jwks = new JWKSet(
                    SIGNING_KEY.toPublicJWK()
            ).toString().getBytes(StandardCharsets.UTF_8);

            JWKS_SERVER.createContext("/jwks", exchange -> {
                exchange.getResponseHeaders().set(
                        "Content-Type",
                        "application/json"
                );

                exchange.sendResponseHeaders(200, jwks.length);

                try (OutputStream output = exchange.getResponseBody()) {
                    output.write(jwks);
                }
            });

            JWKS_SERVER.start();
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    @Autowired
    private JwtDecoder jwtDecoder;

    @DynamicPropertySource
    static void configureJwtDecoderProperties(
            DynamicPropertyRegistry registry) {

        registry.add(
                "spring.security.oauth2.resourceserver.jwt.issuer-uri",
                () -> ISSUER
        );

        registry.add(
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> JWKS_URI
        );

        registry.add(
                "spring.security.oauth2.resourceserver.jwt.audiences[0]",
                () -> EXPECTED_AUDIENCE
        );
    }

    @AfterAll
    static void stopJwksServer() {
        JWKS_SERVER.stop(0);
    }

    @Test
    void acceptsValidTokenSignedByTrustedJwksKey() throws Exception {
        String token = createSignedToken(
                ISSUER,
                EXPECTED_AUDIENCE
        );

        Jwt jwt = jwtDecoder.decode(token);

        assertThat(jwt.getIssuer())
                .hasToString(ISSUER);
        assertThat(jwt.getAudience())
                .containsExactly(EXPECTED_AUDIENCE);
        assertThat(jwt.getSubject())
                .isEqualTo("aegisflow-decoder-integration-test");
        assertThat(jwt.getExpiresAt())
                .isNotNull()
                .isAfter(Instant.now());
    }

    @Test
    void rejectsTokenSignedByTrustedKeyWithWrongIssuer()
            throws Exception {

        String token = createSignedToken(
                "https://invalid.example/issuer",
                EXPECTED_AUDIENCE
        );

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenSignedByTrustedKeyWithWrongAudience()
            throws Exception {

        String token = createSignedToken(
                ISSUER,
                "another-api"
        );

        assertThatThrownBy(() -> jwtDecoder.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenWithTamperedSignature() throws Exception {
        String token = createSignedToken(
                ISSUER,
                EXPECTED_AUDIENCE
        );

        String tamperedToken = tamperSignature(token);

        assertThatThrownBy(() -> jwtDecoder.decode(tamperedToken))
                .isInstanceOf(JwtException.class);
    }

    private static String createSignedToken(
            String issuer,
            String audience) throws JOSEException {

        Instant now = Instant.now();

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("aegisflow-decoder-integration-test")
                .audience(audience)
                .issueTime(Date.from(now.minusSeconds(30)))
                .notBeforeTime(Date.from(now.minusSeconds(10)))
                .expirationTime(Date.from(now.plusSeconds(300)))
                .jwtID(UUID.randomUUID().toString())
                .build();

        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(KEY_ID)
                .build();

        SignedJWT signedJWT = new SignedJWT(header, claims);
        signedJWT.sign(new RSASSASigner(SIGNING_KEY));

        return signedJWT.serialize();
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
