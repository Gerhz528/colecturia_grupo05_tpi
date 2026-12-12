package com.colecturia.backend.integraciones.solvencia;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/solvencia")
public class SolvenciaRegistroPersonasController {

    private final SolvenciaIntegracionService service;

    public SolvenciaRegistroPersonasController(
            SolvenciaIntegracionService service) {

        this.service = service;
    }

    @GetMapping
    public ResponseEntity<SolvenciaIntegracionResponse> consultar(

            @RequestParam("identificador")
            String identificador,

            @RequestParam("rol")
            String rol,

            @RequestParam("tipo_tramite")
            String tipoTramite) {

        return ResponseEntity.ok()

                .header(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                )

                .body(
                        service.consultarParaRegistroPersonas(
                                identificador,
                                rol,
                                tipoTramite
                        )
                );
    }
}