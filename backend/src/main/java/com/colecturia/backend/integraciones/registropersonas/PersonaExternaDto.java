package com.colecturia.backend.integraciones.registropersonas;

import java.math.BigDecimal;

public record PersonaExternaDto(
        String identificador,
        String carnet,
        String nombre,
        String calidad,
        boolean activo,
        BigDecimal mensualidad
) {
}
