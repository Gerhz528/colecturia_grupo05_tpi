package com.colecturia.backend.service;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.exception.CobroException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class IdempotenciaCobroService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public IdempotenciaCobroService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ComprobanteResponse recuperarOReservar(UUID usuarioId, UUID clave, CobroRequest request) {
        if (clave == null) {
            throw CobroException.invalid("Idempotency-Key", "El encabezado Idempotency-Key es obligatorio.");
        }
        String huella = huella(request);
        // PostgreSQL espera una reserva concurrente de esta misma clave. En READ COMMITTED,
        // la consulta siguiente ve su resultado confirmado. Si falla, la reserva se revierte.
        jdbc.update("""
                INSERT INTO solicitud_cobro (usuario_id, clave, huella)
                VALUES (?, ?, ?) ON CONFLICT (usuario_id, clave) DO NOTHING
                """, usuarioId, clave, huella);
        return jdbc.queryForObject("""
                SELECT huella, respuesta::text FROM solicitud_cobro WHERE usuario_id = ? AND clave = ?
                """, (rs, row) -> {
            if (!huella.equals(rs.getString("huella"))) {
                throw CobroException.conflict("La clave de idempotencia ya fue utilizada con otros datos.");
            }
            String respuesta = rs.getString("respuesta");
            return respuesta == null ? null : json.readValue(respuesta, ComprobanteResponse.class);
        }, usuarioId, clave);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void completar(UUID usuarioId, UUID clave, ComprobanteResponse response) {
        int updated = jdbc.update("""
                UPDATE solicitud_cobro SET cobro_id = ?, respuesta = CAST(? AS jsonb)
                WHERE usuario_id = ? AND clave = ? AND cobro_id IS NULL
                """, response.getCobroId(), json.writeValueAsString(response), usuarioId, clave);
        if (updated != 1) {
            throw new IllegalStateException("La reserva de idempotencia no pudo completarse");
        }
    }

    String huella(CobroRequest request) {
        String contenido = json.writeValueAsString(List.of(
                request.getPersonaId().toString(), request.getTurnoCajaId().toString(), request.getMedioPago(),
                request.getReferenciaPago() == null ? "" : request.getReferenciaPago().trim(),
                request.getImporte().stripTrailingZeros().toPlainString(),
                request.getObligacionesIds().stream().map(UUID::toString).sorted().toList()));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(contenido.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no esta disponible", ex);
        }
    }
}
