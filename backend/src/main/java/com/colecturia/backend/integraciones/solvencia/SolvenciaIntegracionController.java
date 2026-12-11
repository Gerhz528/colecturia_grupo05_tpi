package com.colecturia.backend.integraciones.solvencia;

import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/integraciones/solvencia")
public class SolvenciaIntegracionController {
    private final SolvenciaIntegracionService service;

    public SolvenciaIntegracionController(SolvenciaIntegracionService service) {
        this.service = service;
    }

    @GetMapping("/{identificador}")
    public ResponseEntity<SolvenciaIntegracionResponse> consultar(
            @PathVariable String identificador,
            @RequestParam(required = false) List<String> concepto) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.consultarSolvencia(identificador, concepto));
    }
}
