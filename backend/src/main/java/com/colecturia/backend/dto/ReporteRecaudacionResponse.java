package com.colecturia.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ReporteRecaudacionResponse(
    LocalDate fechaInicio,
    LocalDate fechaFin,
    BigDecimal totalGeneral,
    BigDecimal totalEfectivo,
    BigDecimal totalCheque,
    BigDecimal totalTarjeta,
    BigDecimal totalAnulado,
    List<DetalleRecaudacion> detalles
) {
    public record DetalleRecaudacion(
        String fecha,
        String caja,
        int cantidadCobros,
        BigDecimal montoEfectivo,
        BigDecimal montoCheque,
        BigDecimal montoTarjeta,
        BigDecimal montoAnulado
    ) {}
}