package com.colecturia.backend.controller;

import com.colecturia.backend.dto.CatalogoResponse;
import com.colecturia.backend.service.CatalogoAdministracionService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/catalogo/aranceles")
public class CatalogoAdministracionController {

    private final CatalogoAdministracionService catalogo;

    public CatalogoAdministracionController(CatalogoAdministracionService catalogo) {
        this.catalogo = catalogo;
    }

    public record CrearArancelRequest(String nombre, String descripcion) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogoResponse.Arancel crear(
            @RequestBody CrearArancelRequest solicitud,
            @AuthenticationPrincipal Jwt token) {
        return catalogo.crear(solicitud.nombre(), solicitud.descripcion(), token);
    }

    public record CambiarEstadoRequest(Boolean activo) {}

    @PatchMapping("/{arancelId}/estado")
    public CatalogoResponse.Arancel cambiarEstado(
            @PathVariable("arancelId") UUID arancelId,
            @RequestBody CambiarEstadoRequest solicitud,
            @AuthenticationPrincipal Jwt token) {
        return catalogo.cambiarEstado(arancelId, solicitud.activo(), token);
    }
}
