package com.colecturia.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record TurnoCajaResponse(UUID turnoCajaId, String caja, LocalDate fecha, String estado,
        UUID abiertoPor, LocalDateTime cerradoEn, BigDecimal totalEfectivo, BigDecimal totalCheque,
        BigDecimal totalTarjeta, BigDecimal totalCobrado, BigDecimal efectivoContado,
        BigDecimal diferenciaEfectivo, String observacionCierre) {
}
