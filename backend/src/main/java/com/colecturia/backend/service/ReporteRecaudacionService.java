package com.colecturia.backend.service;

import com.colecturia.backend.dto.ReporteRecaudacionResponse;
import com.colecturia.backend.exception.CobroException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class ReporteRecaudacionService {
    private final JdbcTemplate jdbc;
    private final AccesoCajaService acceso;

    public ReporteRecaudacionService(JdbcTemplate jdbc, AccesoCajaService acceso) {
        this.jdbc = jdbc;
        this.acceso = acceso;
    }

    @Transactional(readOnly = true)
    public ReporteRecaudacionResponse generar(LocalDate inicio, LocalDate fin, Jwt token) {
        acceso.exigirColectorGeneral(token);

        if (inicio == null || fin == null || inicio.isAfter(fin)) {
            throw CobroException.invalid("fechas", "El rango de fechas es inválido.");
        }

        String sql = """
            SELECT 
                c.fecha_cobro::date AS fecha,
                COALESCE(t.caja, 'CAJA-DESCONOCIDA') AS caja,
                COUNT(DISTINCT c.id) AS cantidad,
                COALESCE(SUM(CASE WHEN c.medio_pago = 'EFECTIVO' AND c.anulado IS NULL THEN c.total ELSE 0 END), 0) AS efectivo,
                COALESCE(SUM(CASE WHEN c.medio_pago = 'CHEQUE' AND c.anulado IS NULL THEN c.total ELSE 0 END), 0) AS cheque,
                COALESCE(SUM(CASE WHEN c.medio_pago = 'TARJETA' AND c.anulado IS NULL THEN c.total ELSE 0 END), 0) AS tarjeta,
                COALESCE(SUM(CASE WHEN c.anulado IS NOT NULL THEN c.total ELSE 0 END), 0) AS anulado
            FROM cobro c
            LEFT JOIN turno_caja t ON t.id = c.turno_caja_id
            WHERE c.fecha_cobro::date BETWEEN ? AND ?
            GROUP BY c.fecha_cobro::date, t.caja
            ORDER BY c.fecha_cobro::date DESC
        """;

        List<ReporteRecaudacionResponse.DetalleRecaudacion> detalles = jdbc.query(sql, (rs, row) -> {
            return new ReporteRecaudacionResponse.DetalleRecaudacion(
                rs.getDate("fecha").toString(),
                rs.getString("caja"),
                rs.getInt("cantidad"),
                rs.getBigDecimal("efectivo"),
                rs.getBigDecimal("cheque"),
                rs.getBigDecimal("tarjeta"),
                rs.getBigDecimal("anulado")
            );
        }, inicio, fin);

        BigDecimal totalGeneral = BigDecimal.ZERO;
        BigDecimal totalEfectivo = BigDecimal.ZERO;
        BigDecimal totalCheque = BigDecimal.ZERO;
        BigDecimal totalTarjeta = BigDecimal.ZERO;
        BigDecimal totalAnulado = BigDecimal.ZERO;

        for (var d : detalles) {
            totalGeneral = totalGeneral.add(d.montoEfectivo()).add(d.montoCheque()).add(d.montoTarjeta());
            totalEfectivo = totalEfectivo.add(d.montoEfectivo());
            totalCheque = totalCheque.add(d.montoCheque());
            totalTarjeta = totalTarjeta.add(d.montoTarjeta());
            totalAnulado = totalAnulado.add(d.montoAnulado());
        }

        return new ReporteRecaudacionResponse(
            inicio, fin, totalGeneral, totalEfectivo, totalCheque, totalTarjeta, totalAnulado, detalles
        );
    }
}