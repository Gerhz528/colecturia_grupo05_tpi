package com.colecturia.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record CierreTurnoRequest(
        @NotNull(message = "El efectivo contado es obligatorio")
        @DecimalMin(value = "0.00", message = "El efectivo contado no puede ser negativo")
        @Digits(integer = 12, fraction = 2, message = "El efectivo admite hasta 12 enteros y 2 decimales")
        BigDecimal efectivoContado,
        @Size(max = 1000, message = "La observacion admite hasta 1000 caracteres") String observacion) {
}
