package com.colecturia.backend;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("oidc")
@RequestMapping("/api/v1/pruebas")
public class AccesoPruebaController {

    private final RolUsuarioService rolUsuarioService;

    public AccesoPruebaController(RolUsuarioService rolUsuarioService) {
        this.rolUsuarioService = rolUsuarioService;
    }


    @GetMapping("/perfil")
    public Map<String, String> consultarPerfil(@AuthenticationPrincipal Jwt token) {
        List<String> roles = rolUsuarioService.consultarRoles(token);
        String rol = roles.isEmpty() ? "SIN_ASIGNAR" : String.join(", ", roles);
        return Map.of("rol", rol);
    }

    @GetMapping("/caja")
    public Map<String, String> comprobarCaja(@AuthenticationPrincipal Jwt token) {
        if (!rolUsuarioService.consultarRoles(token).contains("COLECTOR")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return Map.of("mensaje", "Acceso a caja permitido");
    }


}