
package com.aegisflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;

class JwtTimestampValidatorTest {

    private static final Instant FIXED_NOW =
            Instant.parse("2026-12-15T12:00:00Z");

    @Test
    void rejectsExpiredTokenUsingFixedClock() {
        Jwt expiredJwt = Jwt.withTokenValue("expired-token")
                .header("alg", "RS256")
                .issuedAt(FIXED_NOW.minusSeconds(1200))
                .expiresAt(FIXED_NOW.minusSeconds(600))
                .build();

        OAuth2TokenValidatorResult result =
                validator().validate(expiredJwt);

        assertThat(result.hasErrors()).isTrue();
    }

    @Test
    void rejectsTokenNotYetValidUsingFixedClock() {
        Jwt notYetValidJwt = Jwt.withTokenValue("not-yet-valid-token")
                .header("alg", "RS256")
                .issuedAt(FIXED_NOW.minusSeconds(60))
                .notBefore(FIXED_NOW.plusSeconds(600))
                .expiresAt(FIXED_NOW.plusSeconds(1200))
                .build();

        OAuth2TokenValidatorResult result =
                validator().validate(notYetValidJwt);

        assertThat(result.hasErrors()).isTrue();
    }

    @Test
    void acceptsTokenValidAtFixedInstant() {
        Jwt validJwt = Jwt.withTokenValue("valid-token")
                .header("alg", "RS256")
                .issuedAt(FIXED_NOW.minusSeconds(60))
                .notBefore(FIXED_NOW.minusSeconds(30))
                .expiresAt(FIXED_NOW.plusSeconds(600))
                .build();

        OAuth2TokenValidatorResult result =
                validator().validate(validJwt);

        assertThat(result.hasErrors()).isFalse();
    }

    private static JwtTimestampValidator validator() {
        JwtTimestampValidator validator =
                new JwtTimestampValidator();

        validator.setClock(
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );

        return validator;
    }
}
