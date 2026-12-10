package com.colecturia.backend.controller;

import com.colecturia.backend.dto.EstadoCuentaResponse;
import com.colecturia.backend.service.EstadoCuentaService;
import com.colecturia.backend.service.IdentidadOperacionService;
import com.colecturia.backend.exception.CobroException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/estado-cuenta")
public class EstadoCuentaController {
    private final EstadoCuentaService estadoCuentaService;
    private final IdentidadOperacionService identidades;

    public EstadoCuentaController(EstadoCuentaService estadoCuentaService, IdentidadOperacionService identidades) {
        this.estadoCuentaService = estadoCuentaService;
        this.identidades = identidades;
    }

    @GetMapping("/{personaId}")
    public ResponseEntity<EstadoCuentaResponse> consultar(@PathVariable UUID personaId, @AuthenticationPrincipal Jwt token) {
        identidades.exigirAccesoPersona(identidades.resolver(token), personaId);
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(estadoCuentaService.consultarEstadoCuenta(personaId));
    }

    @GetMapping
    public ResponseEntity<EstadoCuentaResponse> buscarPorCarnet(@RequestParam String carnet, @AuthenticationPrincipal Jwt token) {
        if (!identidades.resolver(token).esColector()) throw CobroException.forbidden("La busqueda de titulares requiere un rol de caja.");
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(estadoCuentaService.buscarPorCarnet(carnet));
    }
}
