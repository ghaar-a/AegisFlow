
package com.aegisflow.adapter.in.web.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class RealmRolesConverterTest {

    private final RealmRolesConverter converter =
            new RealmRolesConverter();

    @Test
    void convertsAllSupportedRealmRoles() {
        Jwt jwt = jwtWithRealmAccess(Map.of(
                "roles",
                List.of(
                        "ADMIN",
                        "SECURITY_ANALYST",
                        "DEVELOPER",
                        "AUDITOR"
                )
        ));

        assertThat(authorities(jwt))
                .containsExactly(
                        "ROLE_ADMIN",
                        "ROLE_AUDITOR",
                        "ROLE_DEVELOPER",
                        "ROLE_SECURITY_ANALYST"
                );
    }

    @Test
    void ignoresUnsupportedRoles() {
        Jwt jwt = jwtWithRealmAccess(Map.of(
                "roles",
                List.of(
                        "ADMIN",
                        "SUPERUSER",
                        "offline_access",
                        "uma_authorization"
                )
        ));

        assertThat(authorities(jwt))
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void returnsNoAuthoritiesWhenRealmAccessIsMissing() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("test-user")
                .build();

        assertThat(converter.convert(jwt)).isEmpty();
    }

    @Test
    void returnsNoAuthoritiesWhenRolesClaimIsMissing() {
        Jwt jwt = jwtWithRealmAccess(Map.of());

        assertThat(converter.convert(jwt)).isEmpty();
    }

    @Test
    void ignoresNonStringRoleValues() {
        Jwt jwt = jwtWithRealmAccess(Map.of(
                "roles",
                List.of("DEVELOPER", 123, true)
        ));

        assertThat(authorities(jwt))
                .containsExactly("ROLE_DEVELOPER");
    }

    @Test
    void ignoresMalformedRealmAccessClaim() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("realm_access", "invalid")
                .build();

        assertThat(converter.convert(jwt)).isEmpty();
    }

    private Jwt jwtWithRealmAccess(Map<String, Object> realmAccess) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("test-user")
                .claim("realm_access", realmAccess)
                .build();
    }

    private List<String> authorities(Jwt jwt) {
        return converter.convert(jwt)
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }
}
