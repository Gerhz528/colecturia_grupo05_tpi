package com.colecturia.backend.controller;

import com.colecturia.backend.dto.AperturaTurnoRequest;
import com.colecturia.backend.dto.CierreTurnoRequest;
import com.colecturia.backend.dto.TurnoCajaResponse;
import com.colecturia.backend.service.TurnoCajaService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/turnos-caja")
public class TurnoCajaController {
    private final TurnoCajaService service;

    public TurnoCajaController(TurnoCajaService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<TurnoCajaResponse> abrir(@Valid @RequestBody AperturaTurnoRequest request,
            @AuthenticationPrincipal Jwt token) {
        var turno = service.abrir(request, token);
        return ResponseEntity.created(URI.create("/api/v1/turnos-caja/" + turno.turnoCajaId())).body(turno);
    }

    @GetMapping("/actual")
    public TurnoCajaResponse actual(@RequestParam String caja, @AuthenticationPrincipal Jwt token) {
        return service.consultarActual(caja, token);
    }

    @GetMapping("/{turnoId}")
    public TurnoCajaResponse consultar(@PathVariable UUID turnoId, @AuthenticationPrincipal Jwt token) {
        return service.consultar(turnoId, token);
    }

    @PostMapping("/{turnoId}/cierre")
    public TurnoCajaResponse cerrar(@PathVariable UUID turnoId, @Valid @RequestBody CierreTurnoRequest request,
            @AuthenticationPrincipal Jwt token) {
        return service.cerrar(turnoId, request, token);
    }
}
