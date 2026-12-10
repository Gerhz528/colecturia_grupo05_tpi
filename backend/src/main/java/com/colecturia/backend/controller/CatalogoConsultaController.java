package com.colecturia.backend.controller;

import com.colecturia.backend.dto.CatalogoResponse;
import com.colecturia.backend.service.CatalogoConsultaService;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/catalogo/aranceles")
public class CatalogoConsultaController {
    private final CatalogoConsultaService catalogo;

    public CatalogoConsultaController(CatalogoConsultaService catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping
    public ResponseEntity<CatalogoResponse.PaginaAranceles> aranceles(
            @RequestParam(defaultValue = "") String busqueda,
            @RequestParam(defaultValue = "TODOS") String estado,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanio,
            @AuthenticationPrincipal Jwt token) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(catalogo.listarAranceles(busqueda, estado, pagina, tamanio, token));
    }

    @GetMapping("/{arancelId}/tarifas")
    public ResponseEntity<CatalogoResponse.PaginaTarifas> tarifas(@PathVariable UUID arancelId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanio,
            @AuthenticationPrincipal Jwt token) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(catalogo.listarTarifas(arancelId, fecha, pagina, tamanio, token));
    }


    public record EditarArancelRequest(
            String nombre,
            String descripcion
    ) {}




}
