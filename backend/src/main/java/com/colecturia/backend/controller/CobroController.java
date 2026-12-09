package com.colecturia.backend.controller;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.service.CobroService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.net.URI;

@RestController
@RequestMapping("/api/v1/cobros")
public class CobroController {
    private final CobroService cobroService;

    public CobroController(CobroService cobroService) {
        this.cobroService = cobroService;
    }

    @PostMapping
    public ResponseEntity<ComprobanteResponse> registrar(@Valid @RequestBody CobroRequest request) {
        ComprobanteResponse comprobante = cobroService.registrarCobro(request);
        return ResponseEntity.created(URI.create("/api/v1/cobros/" + comprobante.getCobroId()))
                .body(comprobante);
    }

    @GetMapping("/{cobroId}")
    public ResponseEntity<ComprobanteResponse> consultar(@PathVariable UUID cobroId) {
        return ResponseEntity.ok(cobroService.consultarComprobante(cobroId));
    }
}
