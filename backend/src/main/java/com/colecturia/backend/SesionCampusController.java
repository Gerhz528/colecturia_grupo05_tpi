package com.colecturia.backend;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("campus")
@RequestMapping("/api/v1/sesion")
public class SesionCampusController {

    @GetMapping("/me")
    public ResponseEntity<Identidad> consultarSesion(
            @AuthenticationPrincipal OidcUser usuario,
            Authentication autenticacion
    ) {

        List<String> roles = autenticacion.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .filter(rol -> rol.startsWith("ROLE_"))
                .map(rol -> rol.substring(5))
                .sorted()
                .toList();

        String nombre = usuario.getFullName();

        if (nombre == null || nombre.isBlank()) {
            nombre = usuario.getPreferredUsername();
        }

        if (nombre == null || nombre.isBlank()) {
            nombre = usuario.getSubject();
        }

        Identidad identidad = new Identidad(
                usuario.getSubject(),
                nombre,
                roles
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(identidad);
    }

    public record Identidad(
            String identificador,
            String usuario,
            List<String> roles
    ) {}
}