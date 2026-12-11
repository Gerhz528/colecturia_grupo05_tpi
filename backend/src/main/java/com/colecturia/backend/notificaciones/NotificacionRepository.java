package com.colecturia.backend.notificaciones;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class NotificacionRepository {
    private final JdbcTemplate jdbc;

    public NotificacionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<AvisoPendiente> reservar(Duration vigencia, int maxIntentos, String destinatarioPermitido) {
        jdbc.update("""
                UPDATE notificacion SET estado='CANCELADA', reserva_id=NULL, reservada_hasta=NULL,
                    ultimo_error='COBRO_ANULADO_ANTES_DEL_ENVIO'
                WHERE (estado IN ('PENDIENTE','REINTENTO') OR
                    (estado='EN_PROCESO' AND reservada_hasta < clock_timestamp()))
                    AND cobro_id IN (SELECT id FROM cobro WHERE anulado IS NOT NULL)
                """);
        jdbc.update("""
                UPDATE notificacion SET estado='AGOTADA', reserva_id=NULL, reservada_hasta=NULL,
                    ultimo_error='ULTIMO_INTENTO_SIN_CONFIRMACION'
                WHERE estado='EN_PROCESO' AND reservada_hasta < clock_timestamp() AND intentos >= ?
                """, maxIntentos);
        return jdbc.query("""
                WITH candidata AS (
                    SELECT id FROM notificacion
                    WHERE intentos < ? AND destinatario IS NOT NULL
                        AND (? = '' OR lower(destinatario) = lower(?)) AND
                        ((estado IN ('PENDIENTE','REINTENTO') AND proximo_intento_en <= clock_timestamp())
                         OR (estado='EN_PROCESO' AND reservada_hasta < clock_timestamp()))
                    ORDER BY creada_en, id FOR UPDATE SKIP LOCKED LIMIT 1
                )
                UPDATE notificacion n SET estado='EN_PROCESO', intentos=n.intentos+1, reserva_id=?,
                    reservada_hasta=clock_timestamp() + (? * interval '1 millisecond')
                FROM candidata c WHERE n.id=c.id
                RETURNING n.id,n.reserva_id,n.origen,n.asunto,n.mensaje,n.destinatario,n.clave_idempotencia,n.intentos
                """, (rs, row) -> new AvisoPendiente(rs.getObject("id", UUID.class), rs.getObject("reserva_id", UUID.class),
                rs.getString("origen"), rs.getString("asunto"), rs.getString("mensaje"), rs.getString("destinatario"),
                rs.getString("clave_idempotencia"), rs.getInt("intentos")),
                maxIntentos, destinatarioPermitido, destinatarioPermitido,
                UUID.randomUUID(), vigencia.toMillis()).stream().findFirst();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean completar(AvisoPendiente aviso, ClienteMensajeria.Resultado resultado,
            int maxIntentos, Duration demora) {
        String estado = resultado.aceptada() ? "ACEPTADA" : !resultado.reintentable() ? "BLOQUEADA"
                : aviso.intentos() >= maxIntentos ? "AGOTADA" : "REINTENTO";
        return jdbc.update("""
                UPDATE notificacion SET estado=?, id_mensaje=?, ultimo_http=?, ultimo_error=?,
                    enviada_en=CASE WHEN ? THEN clock_timestamp() AT TIME ZONE 'America/El_Salvador' ELSE NULL END,
                    proximo_intento_en=CASE WHEN ? THEN clock_timestamp() + (? * interval '1 millisecond') ELSE NULL END,
                    reserva_id=NULL, reservada_hasta=NULL
                WHERE id=? AND reserva_id=? AND estado='EN_PROCESO'
                """, estado, resultado.idMensaje(), resultado.http(), resultado.error(), resultado.aceptada(),
                "REINTENTO".equals(estado), demora.toMillis(), aviso.id(), aviso.reservaId()) == 1;
    }
}
