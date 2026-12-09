package com.colecturia.backend.controller;

import com.colecturia.backend.service.ComprobanteService;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/public/qr")
public class VerificacionQrController {
    private final ComprobanteService service;

    public VerificacionQrController(ComprobanteService service) { this.service = service; }

    @GetMapping("/{qrUuid}")
    public ResponseEntity<Map<String, Object>> verificar(@PathVariable UUID qrUuid) {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(service.verificar(qrUuid));
    }
}
