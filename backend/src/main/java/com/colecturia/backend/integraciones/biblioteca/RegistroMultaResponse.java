package com.colecturia.backend.integraciones.biblioteca;

import java.math.BigDecimal;
import java.util.UUID;

public record RegistroMultaResponse(
        UUID fine_id,
        BigDecimal monto,
        String estado
) {
}
