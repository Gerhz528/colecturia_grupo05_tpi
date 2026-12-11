package com.colecturia.backend;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("oidc & !campus")
@RequestMapping("/api/v1/sesion")
public class SesionController {

    private final RolUsuarioService rolUsuarioService;

    public SesionController(RolUsuarioService rolUsuarioService) {
        this.rolUsuarioService = rolUsuarioService;
    }

    @GetMapping("/me")
    public Identidad consultarSesion(@AuthenticationPrincipal Jwt token) {
        return new Identidad(
                token.getSubject(),
                token.getClaimAsString("preferred_username"),
                rolUsuarioService.consultarRoles(token)
        );
    }

    public record Identidad(
            String identificador,
            String usuario,
            List<String> roles
    ) {}
}
