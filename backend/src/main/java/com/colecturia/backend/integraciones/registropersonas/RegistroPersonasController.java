package com.colecturia.backend.integraciones.registropersonas;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/integraciones/registro-personas")
public class RegistroPersonasController {

    private final VerificacionPagoCarnetService servicio;
    private final String apiKey;

    public RegistroPersonasController(
            VerificacionPagoCarnetService servicio,
            @Value("${colecturia.integraciones.registro-personas.api-key:}")
            String apiKey) {

        this.servicio = servicio;
        this.apiKey = apiKey;
    }

    @GetMapping("/pago-carnet")
    public ResponseEntity<?> verificarPagoCarnet(
            @RequestHeader(value = "X-API-Key", required = false)
            String claveRecibida,

            @RequestParam String carnet,
            @RequestParam String referencia) {

        if (apiKey.isBlank()) {
            return ResponseEntity.status(503).body(Map.of(
                    "mensaje", "Integracion no disponible"
            ));
        }

        if (claveRecibida == null ||
                !MessageDigest.isEqual(
                        apiKey.getBytes(StandardCharsets.UTF_8),
                        claveRecibida.getBytes(StandardCharsets.UTF_8))) {

            return ResponseEntity.status(401).body(Map.of(
                    "mensaje", "API Key invalida"
            ));
        }

        if (carnet.isBlank() || referencia.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "mensaje", "Carnet y referencia requeridos"
            ));
        }

        boolean pagado = servicio.verificarPago(
                carnet.trim(),
                referencia.trim()
        );

        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(Map.of(
                        "carnet", carnet.trim(),
                        "referencia", referencia.trim(),
                        "pagado", pagado
                ));
    }
}