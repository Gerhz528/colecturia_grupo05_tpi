package com.colecturia.backend.integraciones.solvencia;

import com.colecturia.backend.exception.CobroException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class IdentificadorPersonaResolver {

    private static final int MAX_LONGITUD_IDENTIFICADOR = 100;

    private final JdbcTemplate jdbc;

    public IdentificadorPersonaResolver(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PersonaResuelta resolver(String identificador) {

        if (identificador == null || identificador.isBlank()) {
            throw CobroException.invalid(
                    "identificador",
                    "El identificador institucional es obligatorio."
            );
        }

        String limpio = identificador.trim();

        if (limpio.length() > MAX_LONGITUD_IDENTIFICADOR) {
            throw CobroException.invalid(
                    "identificador",
                    "El identificador no debe exceder 100 caracteres."
            );
        }

        List<Map<String, Object>> personas =
                jdbc.queryForList("""
                    SELECT id, carnet, calidad, activo
                    FROM persona
                    WHERE UPPER(carnet) = UPPER(?)
                    LIMIT 2
                    """, limpio);

        if (personas.isEmpty()) {
            throw CobroException.notFound(
                    "Persona no encontrada para el identificador indicado."
            );
        }

        if (personas.size() > 1) {
            throw CobroException.conflict(
                    "El identificador corresponde a multiples personas."
            );
        }

        Map<String, Object> fila = personas.get(0);

        UUID personaId = fila.get("id") instanceof UUID uuid
                ? uuid
                : UUID.fromString(fila.get("id").toString());

        String carnet = (String) fila.get("carnet");
        String calidad = (String) fila.get("calidad");

        boolean activo = Boolean.TRUE.equals(
                fila.get("activo")
        );

        if (!activo) {
            throw CobroException.conflict(
                    "El titular se encuentra inactivo."
            );
        }

        return new PersonaResuelta(
                personaId,
                carnet,
                calidad,
                activo
        );
    }

    public record PersonaResuelta(
            UUID id,
            String carnet,
            String calidad,
            boolean activo
    ) {
    }
}
