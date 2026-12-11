package com.colecturia.backend.integraciones.biblioteca;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/integraciones/biblioteca")
public class BibliotecaController {
    private final MultaService multas;

    public BibliotecaController(MultaService multas) {
        this.multas = multas;
    }

    @PostMapping("/multas")
    public ResponseEntity<RegistroMultaResponse> registrarMulta(
            @Valid @RequestBody RegistroMultaRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        var resultado = multas.registrarMulta(request, idempotencyKey);
        HttpStatus status = resultado.repetida() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("Idempotency-Replayed", Boolean.toString(resultado.repetida()))
                .body(resultado.multa());
    }
}
