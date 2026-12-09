package com.colecturia.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AperturaTurnoRequest(
        @NotBlank(message = "La caja es obligatoria")
        @Size(max = 20, message = "La caja admite hasta 20 caracteres") String caja) {
}
