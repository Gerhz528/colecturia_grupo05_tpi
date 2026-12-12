package com.colecturia.backend.integraciones.registropersonas;

import com.colecturia.backend.exception.CobroException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/integraciones/registro-personas")
public class RegistroPersonasController {

    private final VerificacionPagoCarnetService servicio;

    public RegistroPersonasController(
            VerificacionPagoCarnetService servicio) {

        this.servicio = servicio;
    }

    @GetMapping("/pago-carnet")
    public ResponseEntity<Map<String, Object>> verificarPagoCarnet(

            @RequestParam("carnet")
            String carnet,

            @RequestParam("referencia")
            String referencia) {

        if (carnet.isBlank()) {
            throw CobroException.invalid(
                    "carnet",
                    "El carnet es obligatorio"
            );
        }

        if (referencia.isBlank()) {
            throw CobroException.invalid(
                    "referencia",
                    "La referencia es obligatoria"
            );
        }

        String carnetNormalizado = carnet.trim();
        String referenciaNormalizada = referencia.trim();

        boolean pagado = servicio.verificarPago(
                carnetNormalizado,
                referenciaNormalizada
        );

        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(Map.of(
                        "carnet", carnetNormalizado,
                        "referencia", referenciaNormalizada,
                        "pagado", pagado
                ));
    }
}