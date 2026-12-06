package com.colecturia.backend;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("oidc & roles-prueba")
@RequestMapping("/api/v1/pruebas")
public class AccesoPruebaController {

    private final Map<String, String> rolesPorSujeto;

    public AccesoPruebaController(
            @Value("${PRUEBA_SUB_COLECTOR}") String sujetoColector,
            @Value("${PRUEBA_SUB_MIEMBRO}") String sujetoMiembro) {
        rolesPorSujeto = Map.of(
                sujetoColector, "COLECTOR",
                sujetoMiembro, "MIEMBRO"
        );
    }

    @GetMapping("/perfil")
    public Map<String, String> consultarPerfil(@AuthenticationPrincipal Jwt token) {
        String rol = rolesPorSujeto.getOrDefault(token.getSubject(), "SIN_ASIGNAR");
        return Map.of("rol", rol);
    }

    @GetMapping("/caja")
    public Map<String, String> comprobarCaja(@AuthenticationPrincipal Jwt token) {
        String rol = rolesPorSujeto.get(token.getSubject());

        if (!"COLECTOR".equals(rol)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return Map.of("mensaje", "Acceso a caja permitido");
    }
}