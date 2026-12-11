package com.colecturia.backend;

import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.web.csrf.CsrfToken;

@RestController
@Profile("campus")
@RequestMapping("/api/v1/sesion")
public class SesionCampusController {

    private final IdentidadCampusService identidadService;

    public SesionCampusController(
            IdentidadCampusService identidadService
    ) {
        this.identidadService = identidadService;
    }

    @GetMapping("/me")
    public ResponseEntity<Identidad> consultarSesion(
            @AuthenticationPrincipal OidcUser usuario,
            Authentication autenticacion
    ) {

        var identidadLocal = identidadService
                .consultarIdentidad(
                        usuario.getIdToken().getIssuer().toString(),
                        usuario.getSubject()
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.FORBIDDEN
                        )
                );

        List<String> roles = autenticacion.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .filter(rol -> rol.startsWith("ROLE_"))
                .map(rol -> rol.substring(5))
                .filter(identidadLocal.roles()::contains)
                .sorted()
                .toList();

        if (roles.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN
            );
        }

        Identidad identidad = new Identidad(
                usuario.getSubject(),
                identidadLocal.usuarioId(),
                identidadLocal.personaId(),
                identidadLocal.nombre(),
                roles
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(identidad);
    }

    public record Identidad(
            String identificador,
            UUID usuarioId,
            UUID personaId,
            String usuario,
            List<String> roles
    ) {}

    @GetMapping("/csrf")
    public ResponseEntity<CsrfToken> consultarCsrf(CsrfToken token) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(token);
    }
}