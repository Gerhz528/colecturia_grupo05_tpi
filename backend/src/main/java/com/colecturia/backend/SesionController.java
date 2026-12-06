package com.colecturia.backend;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("oidc")
public class SesionController {

    public record Identidad(String identificador, String usuario) {}

    @GetMapping("/api/v1/sesion/me")
    public Identidad consultarIdentidad(@AuthenticationPrincipal Jwt token) {
        return new Identidad(
                token.getSubject(),
                token.getClaimAsString("preferred_username")
        );
    }
}
