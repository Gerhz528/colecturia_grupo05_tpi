package com.colecturia.backend.integraciones.biblioteca;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegistroMultaRequest(
        @NotBlank(message = "El identificador institucional es obligatorio.")
        @Size(max = 100, message = "El identificador no debe exceder 100 caracteres.")
        String identificador,

        @NotBlank(message = "La calidad del usuario es obligatoria.")
        @Size(max = 30, message = "La calidad no debe exceder 30 caracteres.")
        String calidad,

        @JsonProperty("dias_retraso")
        @JsonAlias("diasRetraso")
        @NotNull(message = "Los dias de retraso son obligatorios.")
        @Min(value = 1, message = "Los dias de retraso deben ser al menos 1.")
        Integer diasRetraso,

        @JsonProperty("referencia_prestamo")
        @JsonAlias("referenciaPrestamo")
        @NotBlank(message = "La referencia del prestamo es obligatoria.")
        @Size(max = 180, message = "La referencia del prestamo no debe exceder 180 caracteres.")
        String referenciaPrestamo
) {
}
