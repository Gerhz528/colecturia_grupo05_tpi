package com.colecturia.backend.controller;

import com.colecturia.backend.dto.EstadoCuentaResponse;
import com.colecturia.backend.service.EstadoCuentaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/estado-cuenta")
public class EstadoCuentaController {
    private final EstadoCuentaService estadoCuentaService;

    public EstadoCuentaController(EstadoCuentaService estadoCuentaService) {
        this.estadoCuentaService = estadoCuentaService;
    }

    @GetMapping("/{personaId}")
    public ResponseEntity<EstadoCuentaResponse> consultar(@PathVariable UUID personaId) {
        return ResponseEntity.ok(estadoCuentaService.consultarEstadoCuenta(personaId));
    }
}