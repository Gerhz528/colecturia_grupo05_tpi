package com.colecturia.backend.controller;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.service.CobroService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cobros")
public class CobroController {
    private final CobroService cobroService;

    public CobroController(CobroService cobroService) {
        this.cobroService = cobroService;
    }

    @PostMapping
    public ResponseEntity<ComprobanteResponse> registrar(@RequestBody CobroRequest request) {
        return ResponseEntity.ok(cobroService.registrarCobro(request));
    }

    @GetMapping("/{cobroId}")
    public ResponseEntity<ComprobanteResponse> consultar(@PathVariable UUID cobroId) {
        return ResponseEntity.ok(cobroService.consultarComprobante(cobroId));
    }
}