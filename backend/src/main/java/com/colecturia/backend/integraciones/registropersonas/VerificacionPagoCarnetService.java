package com.colecturia.backend.integraciones.registropersonas;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class VerificacionPagoCarnetService {

    private final JdbcTemplate jdbcTemplate;

    public VerificacionPagoCarnetService(
            JdbcTemplate jdbcTemplate) {

        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean verificarPago(
            String carnet,
            String referenciaRenovacion) {

        String sql = """
            SELECT EXISTS (
                SELECT 1
                FROM persona p
                JOIN obligacion o
                    ON o.persona_id = p.id
                JOIN arancel a
                    ON a.id = o.arancel_id
                JOIN detalle_cobro dc
                    ON dc.obligacion_id = o.id
                JOIN cobro c
                    ON c.id = dc.cobro_id
                WHERE p.carnet = ?
                AND o.referencia_origen = ?
                AND p.activo IS TRUE
                AND a.nombre = 'Derecho de carnet'
                AND o.estado = 'PAGADA'
                AND o.monto > 0
                AND dc.vigente IS TRUE
                AND dc.monto >= o.monto
                AND c.anulado IS NULL
                AND c.persona_id = p.id
            )
            """;

        Boolean resultado = jdbcTemplate.queryForObject(
                sql,
                Boolean.class,
                carnet,
                referenciaRenovacion
        );

        return Boolean.TRUE.equals(resultado);
    }
}
