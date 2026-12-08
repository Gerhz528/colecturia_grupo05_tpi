package com.colecturia.backend;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
public class RolUsuarioService {

    private final JdbcTemplate jdbc;

    public RolUsuarioService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<String> consultarRoles(Jwt token) {
        String sujeto = token.getSubject();
        if (sujeto == null) {
            return List.of();
        }

        UUID usuarioId;
        try {
            usuarioId = UUID.fromString(sujeto);
        } catch (IllegalArgumentException e) {
            return List.of();
        }

        if (!usuarioId.toString().equals(sujeto)) {
            return List.of();
        }

        return jdbc.queryForList("""
                SELECT r.nombre
                FROM usuario u
                JOIN usuario_rol ur ON ur.usuario_id = u.id
                JOIN rol r ON r.id = ur.rol_id
                WHERE u.id = ? AND u.activo = TRUE
                ORDER BY r.nombre
                """, String.class, usuarioId);
    }
}
