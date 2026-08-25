package com.corelate.gatewayserver.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakRoleConverterTest {

    private final KeycloakRoleConverter converter = new KeycloakRoleConverter();

    @Test
    void convertMapsRealmRolesToSpringAuthorities() {
        Jwt jwt = jwtWithClaims(Map.of(
                "realm_access", Map.of("roles", List.of(
                        "ACCOUNTS",
                        "APP",
                        "FORM",
                        "MESSAGE",
                        "ORCHESTRATOR",
                        "WORKFLOW_RENDERER",
                        "PORTAL_WORKFLOW_RENDERER",
                        "ROLE_APPLICATION_SESSION_READ"))
        ));

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorities)
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder(
                        "ROLE_ACCOUNTS",
                        "ROLE_APP",
                        "ROLE_FORM",
                        "ROLE_MESSAGE",
                        "ROLE_ORCHESTRATOR",
                        "ROLE_WORKFLOW_RENDERER",
                        "ROLE_PORTAL_WORKFLOW_RENDERER",
                        "ROLE_APPLICATION_SESSION_READ"
                );
    }

    @Test
    void convertMapsClientRolesToSpringAuthorities() {
        Jwt jwt = jwtWithClaims(Map.of(
                "resource_access", Map.of(
                        "corelate-admin-cc", Map.of("roles", List.of("APP", "APPLICATION_SESSION_READ")))
        ));

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorities)
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_APP", "ROLE_APPLICATION_SESSION_READ");
    }

    @Test
    void convertMapsPermissionClaimsToAuthoritiesWithoutRolePrefix() {
        Jwt jwt = jwtWithClaims(Map.of(
                "permissions", List.of("CAN_VIEW_WORKFLOW_SESSIONS", "CAN_RENDER_WORKFLOW", "APPLICATION_SESSION_READ"),
                "authorities", List.of("ROLE_APPLICATION_SESSION_READ")
        ));

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorities)
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder(
                        "CAN_VIEW_WORKFLOW_SESSIONS",
                        "CAN_RENDER_WORKFLOW",
                        "APPLICATION_SESSION_READ",
                        "ROLE_APPLICATION_SESSION_READ"
                );
    }

    @Test
    void convertReturnsNoAuthoritiesWhenRealmRolesAreMissing() {
        Jwt jwt = jwtWithClaims(Map.of("realm_access", Map.of()));

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorities).isEmpty();
    }

    private Jwt jwtWithClaims(Map<String, Object> claims) {
        return new Jwt(
                "token",
                Instant.now(),
                Instant.now().plusSeconds(60),
                Map.of("alg", "none"),
                claims
        );
    }
}
