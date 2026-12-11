package com.colecturia.backend.integraciones.solvencia;

import java.math.BigDecimal;
import java.util.List;

public record SolvenciaIntegracionResponse(
        boolean solvente,
        BigDecimal totalDeuda,
        List<RubroSolvenciaDto> rubros
) {
    public record RubroSolvenciaDto(
            String concepto,
            BigDecimal monto,
            String estado
    ) {
    }
}
