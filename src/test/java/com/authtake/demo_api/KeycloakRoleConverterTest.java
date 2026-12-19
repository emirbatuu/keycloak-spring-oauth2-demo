package com.authtake.demo_api;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeycloakRoleConverterTest {

    private final KeycloakRoleConverter converter = new KeycloakRoleConverter();

    private Jwt jwtWithClaims(Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("dummy-token")
                .header("alg", "RS256")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
        claims.forEach(builder::claim);
        return builder.build();
    }

    @Test
    void mapsRealmAccessRolesToSpringRoleAuthorities() {
        Jwt jwt = jwtWithClaims(Map.of("realm_access", Map.of("roles", List.of("admin", "user"))));
        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        List<String> names = authorities.stream().map(GrantedAuthority::getAuthority).toList();
        assertEquals(List.of("ROLE_admin", "ROLE_user"), names);
    }

    @Test
    void returnsEmptyListWhenRealmAccessMissing() {
        Jwt jwt = jwtWithClaims(Map.of("preferred_username", "student"));
        assertTrue(converter.convert(jwt).isEmpty());
    }

    @Test
    void returnsEmptyListWhenRolesKeyMissing() {
        Jwt jwt = jwtWithClaims(Map.of("realm_access", Map.of()));
        assertTrue(converter.convert(jwt).isEmpty());
    }
}
