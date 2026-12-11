package com.colecturia.backend.controller;

import com.colecturia.backend.dto.ReporteRecaudacionResponse;
import com.colecturia.backend.service.ReporteRecaudacionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/reportes")
public class ReporteRecaudacionController {
    private final ReporteRecaudacionService service;

    public ReporteRecaudacionController(ReporteRecaudacionService service) {
        this.service = service;
    }

    @GetMapping("/recaudacion")
    public ResponseEntity<ReporteRecaudacionResponse> obtenerReporte(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
            @AuthenticationPrincipal Jwt token) {
        return ResponseEntity.ok(service.generar(inicio, fin, token));
    }
}