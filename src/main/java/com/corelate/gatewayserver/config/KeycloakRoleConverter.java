package com.corelate.gatewayserver.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class KeycloakRoleConverter  implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt source) {
        Set<String> authorities = new LinkedHashSet<>();

        Object realmAccess = source.getClaims().get("realm_access");
        addRoles(authorities, rolesFromAccessClaim(realmAccess));
        addResourceAccessRoles(authorities, source.getClaims().get("resource_access"));
        addAuthorities(authorities, source.getClaims().get("authorities"));
        addAuthorities(authorities, source.getClaims().get("permissions"));

        return authorities
                .stream()
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toList());
    }

    private void addResourceAccessRoles(Set<String> authorities, Object resourceAccess) {
        if (!(resourceAccess instanceof Map<?, ?> resourceAccessMap)) {
            return;
        }

        resourceAccessMap.values().forEach(clientAccess -> addRoles(authorities, rolesFromAccessClaim(clientAccess)));
    }

    private List<?> rolesFromAccessClaim(Object accessClaim) {
        if (!(accessClaim instanceof Map<?, ?> accessClaimMap) || accessClaimMap.isEmpty()) {
            return List.of();
        }

        Object roles = accessClaimMap.get("roles");
        if (!(roles instanceof List<?> roleList)) {
            return List.of();
        }

        return roleList;
    }

    private void addRoles(Set<String> authorities, List<?> roles) {
        roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(String::trim)
                .filter(roleName -> !roleName.isEmpty())
                .map(roleName -> roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName)
                .forEach(authorities::add);
    }

    private void addAuthorities(Set<String> authorities, Object claimValue) {
        if (!(claimValue instanceof List<?> values)) {
            return;
        }

        values.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(String::trim)
                .filter(authority -> !authority.isEmpty())
                .forEach(authorities::add);
    }
}
