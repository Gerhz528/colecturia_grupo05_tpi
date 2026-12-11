package com.colecturia.backend.controller;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.dto.ComprobanteConsultaResponse;
import com.colecturia.backend.dto.PaginaComprobantesResponse;
import com.colecturia.backend.service.CobroService;
import com.colecturia.backend.service.ComprobanteService;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ContentDisposition;
import jakarta.validation.Valid;
import com.colecturia.backend.exception.CobroException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

import java.util.UUID;
import java.net.URI;

@RestController
@RequestMapping("/api/v1/cobros")
public class CobroController {
    private final CobroService cobroService;
    private final ComprobanteService comprobantes;


    public CobroController(CobroService cobroService, ComprobanteService comprobantes) {
        this.cobroService = cobroService;
        this.comprobantes = comprobantes;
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

    @GetMapping
    public ResponseEntity<PaginaComprobantesResponse> listar(@RequestParam(required = false) String carnet,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamanio,
            @AuthenticationPrincipal Jwt token) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(comprobantes.listar(carnet, pagina, tamanio, token));
    }

    @GetMapping("/{cobroId}")
    public ResponseEntity<ComprobanteConsultaResponse> consultar(@PathVariable UUID cobroId, @AuthenticationPrincipal Jwt token) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(comprobantes.consultar(cobroId, token));
    }

    @GetMapping(value = "/{cobroId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> descargar(@PathVariable UUID cobroId, @AuthenticationPrincipal Jwt token) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("comprobante-" + cobroId + ".pdf").build().toString())
                .body(comprobantes.descargar(cobroId, token));
    }

    public record AnularCobroRequest(String motivo) {}

    @PostMapping("/{cobroId}/anulacion")
    public ResponseEntity<Map<String, Object>> anular(
            @PathVariable("cobroId") UUID cobroId,
            @RequestBody AnularCobroRequest solicitud,
            @AuthenticationPrincipal Jwt token) {

        return ResponseEntity.ok()
                .body(cobroService.anularCobro(
                        cobroId,
                        solicitud.motivo(),
                        token
                ));
    }
}
