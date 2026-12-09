package com.colecturia.backend.service;

import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class AuditoriaCajaService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public AuditoriaCajaService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(UUID usuarioId, String accion, String entidad, UUID entidadId, Map<String, ?> detalle) {
        jdbc.update("""
                INSERT INTO evento_auditoria (usuario_id, accion, entidad, entidad_id, detalle)
                VALUES (?, ?, ?, ?, CAST(? AS jsonb))
                """, usuarioId, accion, entidad, entidadId, json.writeValueAsString(detalle));
    }
}
