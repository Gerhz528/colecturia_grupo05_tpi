package com.colecturia.backend.controller;

import com.colecturia.backend.dto.EstadoCuentaResponse;
import com.colecturia.backend.service.EstadoCuentaService;
import com.colecturia.backend.service.IdentidadOperacionService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/solvencia")
public class SolvenciaController {
    private final EstadoCuentaService estadoCuentaService;
    private final IdentidadOperacionService identidades;

    public SolvenciaController(EstadoCuentaService estadoCuentaService, IdentidadOperacionService identidades) {
        this.estadoCuentaService = estadoCuentaService;
        this.identidades = identidades;
    }

    @GetMapping("/{personaId}")
    public ResponseEntity<Map<String, Object>> consultar(@PathVariable UUID personaId, @AuthenticationPrincipal Jwt token) {
        identidades.exigirAccesoPersona(identidades.resolver(token), personaId);
        EstadoCuentaResponse estado = estadoCuentaService.consultarEstadoCuenta(personaId);
        return ResponseEntity.ok(Map.of(
            "solvente", estado.isSolvente(),
            "totalDeuda", estado.getTotalDeuda(),
            "motivo", estado.isSolvente() ? "" : "Tiene obligaciones pendientes"
        ));
    }
}
