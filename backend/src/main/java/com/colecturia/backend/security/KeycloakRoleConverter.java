package com.colecturia.backend.security;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

public class KeycloakRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private static final Set<String> APPLICATION_ROLES = Set.of(
            "COLECTOR", "COLECTOR_GENERAL", "MIEMBRO", "ADMIN_TECNICO",
            "SERVICIO_BIBLIOTECA", "SERVICIO_GRADO");

    private final String audience;

    public KeycloakRoleConverter(String audience) {
        this.audience = audience;
    }

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        addRoles(jwt.getClaim("realm_access"), authorities);
        Object resourceAccess = jwt.getClaim("resource_access");
        if (resourceAccess instanceof Map<?, ?> clients) {
            // Los roles de otros clientes no otorgan permisos sobre esta API.
            addRoles(clients.get(audience), authorities);
        }
        return authorities;
    }

    private void addRoles(Object access, Set<GrantedAuthority> authorities) {
        if (access instanceof Map<?, ?> claims && claims.get("roles") instanceof Collection<?> roles) {
            for (Object role : roles) {
                if (role instanceof String name && APPLICATION_ROLES.contains(name)) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + name));
                }
            }
        }
    }
}
