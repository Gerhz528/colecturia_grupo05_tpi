package com.colecturia.backend;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@Profile("campus")
public class IdentidadCampusService {

    private final JdbcTemplate jdbc;

    public IdentidadCampusService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<IdentidadLocal> consultarIdentidad(
            String issuer,
            String subject
    ) {

        if (issuer == null || subject == null
                || issuer.isBlank() || subject.isBlank()) {
            return Optional.empty();
        }

        return jdbc.query("""
                SELECT
                    u.id AS usuario_id,
                    u.username,
                    p.id AS persona_id,
                    p.nombre,
                    r.nombre AS rol
                FROM usuario u
                JOIN persona p ON p.id = u.persona_id
                JOIN usuario_rol ur ON ur.usuario_id = u.id
                JOIN rol r ON r.id = ur.rol_id
                WHERE u.idp_issuer = ?
                  AND u.idp_subject = ?
                  AND u.activo = TRUE
                  AND p.activo = TRUE
                ORDER BY r.nombre
                """,

                rs -> {

                    if (!rs.next()) {
                        return Optional.<IdentidadLocal>empty();
                    }

                    UUID usuarioId =
                            rs.getObject("usuario_id", UUID.class);

                    UUID personaId =
                            rs.getObject("persona_id", UUID.class);

                    String username = rs.getString("username");
                    String nombre = rs.getString("nombre");

                    var roles = new java.util.ArrayList<String>();

                    do {
                        roles.add(rs.getString("rol"));
                    } while (rs.next());

                    return Optional.of(
                            new IdentidadLocal(
                                    usuarioId,
                                    personaId,
                                    username,
                                    nombre,
                                    List.copyOf(roles)
                            )
                    );
                },

                issuer,
                subject
        );
    }

    public record IdentidadLocal(
            UUID usuarioId,
            UUID personaId,
            String username,
            String nombre,
            List<String> roles
    ) {}
}