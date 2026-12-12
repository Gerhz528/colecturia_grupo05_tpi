package com.colecturia.backend.integraciones.registropersonas;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record PersonaExternaDto(

        String identificador,

        String estado,

        @JsonProperty("cuota_mensual")
        BigDecimal cuotaMensual,

        String calidad,

        BigDecimal cum

) {
}