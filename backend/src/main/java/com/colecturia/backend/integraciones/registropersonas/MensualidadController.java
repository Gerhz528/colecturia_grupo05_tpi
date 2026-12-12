package com.colecturia.backend.integraciones.registropersonas;

import com.colecturia.backend.exception.CobroException;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Map;

@RestController
@Profile("campus")
@RequestMapping("/api/v1/mensualidades")
public class MensualidadController {

    private final MensualidadOperacionService servicio;

    public MensualidadController(
            MensualidadOperacionService servicio) {

        this.servicio = servicio;
    }

    @GetMapping("/cuota/{identificador}")
    public ResponseEntity<MensualidadOperacionService.CuotaResponse>
    consultarCuota(
            @PathVariable("identificador")
            String identificador,

            @AuthenticationPrincipal
            Jwt token) {

        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(servicio.consultarCuota(
                        identificador,
                        token
                ));
    }

    @PostMapping("/generar")
    public ResponseEntity<
            GeneracionMensualidadService.MensualidadResultado>
    generarMensualidad(
            @RequestBody GenerarMensualidadRequest solicitud,

            @AuthenticationPrincipal Jwt token) {

        if (solicitud == null
                || solicitud.periodo() == null
                || solicitud.periodo().isBlank()) {

            throw CobroException.invalid(
                    "periodo",
                    "El periodo es obligatorio."
            );
        }

        YearMonth periodo;

        try {

            periodo = YearMonth.parse(
                    solicitud.periodo().trim()
            );

        } catch (DateTimeParseException ex) {

            throw CobroException.invalid(
                    "periodo",
                    "El formato requerido es AAAA-MM."
            );
        }

        var resultado = servicio.generarMensualidad(
                solicitud.identificador(),
                periodo,
                solicitud.fechaVencimiento(),
                token
        );

        HttpStatus estado = resultado.creada()
                ? HttpStatus.CREATED
                : HttpStatus.OK;

        return ResponseEntity.status(estado)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(resultado);
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Map<String, Object>>
    manejarErrorRegistroPersonas(RestClientException ex) {

        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(Map.of(
                        "error_code",
                        "ERR_REGISTRO_PERSONAS_NO_DISPONIBLE",
                        "message",
                        "No fue posible consultar la cuota mensual."
                ));
    }

    public record GenerarMensualidadRequest(
            String identificador,
            String periodo,
            LocalDate fechaVencimiento
    ) {
    }
}