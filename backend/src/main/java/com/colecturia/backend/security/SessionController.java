package com.colecturia.backend.security;

import java.util.List;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SessionController {

    @GetMapping("/api/v1/sesion")
    public SessionResponse currentSession(JwtAuthenticationToken authentication) {
        Jwt jwt = authentication.getToken();
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring(5))
                .sorted()
                .toList();
        return new SessionResponse(jwt.getSubject(), jwt.getClaimAsString("iss"),
                jwt.getClaimAsString("preferred_username"), jwt.getClaimAsString("name"), roles);
    }

    @GetMapping("/api/v1/seguridad/prueba-colector")
    @PreAuthorize("hasAnyRole('COLECTOR', 'COLECTOR_GENERAL')")
    public Map<String, String> collectorCheck() {
        return Map.of("mensaje", "Acceso de colecturia autorizado.");
    }

    public record SessionResponse(String sujeto, String emisor, String nombre_usuario,
            String nombre, List<String> roles) {
    }
}
