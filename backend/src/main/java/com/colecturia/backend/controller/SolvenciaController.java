package com.colecturia.backend.controller;

import com.colecturia.backend.dto.EstadoCuentaResponse;
import com.colecturia.backend.service.EstadoCuentaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/solvencia")
public class SolvenciaController {
    private final EstadoCuentaService estadoCuentaService;

    public SolvenciaController(EstadoCuentaService estadoCuentaService) {
        this.estadoCuentaService = estadoCuentaService;
    }

    @GetMapping("/{personaId}")
    public ResponseEntity<Map<String, Object>> consultar(@PathVariable UUID personaId) {
        EstadoCuentaResponse estado = estadoCuentaService.consultarEstadoCuenta(personaId);
        return ResponseEntity.ok(Map.of(
            "solvente", estado.isSolvente(),
            "totalDeuda", estado.getTotalDeuda(),
            "motivo", estado.isSolvente() ? "" : "Tiene obligaciones pendientes"
        ));
    }
}