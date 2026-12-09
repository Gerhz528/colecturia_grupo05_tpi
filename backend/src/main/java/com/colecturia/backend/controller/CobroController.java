package com.colecturia.backend.controller;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.service.CobroService;
import jakarta.validation.Valid;
import com.colecturia.backend.exception.CobroException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
    public ResponseEntity<ComprobanteResponse> registrar(@Valid @RequestBody CobroRequest request,
            @RequestHeader("Idempotency-Key") String clave, @AuthenticationPrincipal Jwt token) {
        UUID identificador;
        try {
            identificador = UUID.fromString(clave);
            if (!identificador.toString().equalsIgnoreCase(clave)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException ex) {
            throw CobroException.invalid("Idempotency-Key", "La clave de idempotencia debe ser un UUID valido.");
        }
        var resultado = cobroService.registrarCobro(request, identificador, token);
        ComprobanteResponse comprobante = resultado.comprobante();
        return ResponseEntity.status(resultado.repetido() ? 200 : 201)
                .location(URI.create("/api/v1/cobros/" + comprobante.getCobroId()))
                .header("Idempotency-Replayed", Boolean.toString(resultado.repetido()))
                .body(comprobante);
    }

    @GetMapping("/{cobroId}")
    public ResponseEntity<ComprobanteResponse> consultar(@PathVariable UUID cobroId) {
        return ResponseEntity.ok(cobroService.consultarComprobante(cobroId));
    }
}
