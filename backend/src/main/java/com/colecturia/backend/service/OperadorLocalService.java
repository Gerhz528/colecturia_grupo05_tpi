package com.colecturia.backend.service;

import com.colecturia.backend.exception.CobroException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Seleccion explicita de un usuario existente; disponible solamente en desarrollo local. */
@Service
@Profile("dev-local & !oidc")
public class OperadorLocalService {
    private final JdbcTemplate jdbc;
    private final HttpServletRequest request;

    public OperadorLocalService(JdbcTemplate jdbc, HttpServletRequest request) {
        this.jdbc = jdbc;
        this.request = request;
    }

    public List<Operador> listar() {
        var resultado = new LinkedHashMap<UUID, Operador>();
        jdbc.query("""
                SELECT u.id, u.username, COALESCE(p.nombre, u.username) AS nombre,
                       p.carnet, COALESCE(p.calidad, 'EMPLEADO') AS calidad, r.nombre AS rol
                FROM usuario u
                JOIN usuario_rol ur ON ur.usuario_id = u.id
                JOIN rol r ON r.id = ur.rol_id
                LEFT JOIN persona p ON p.id = u.persona_id
                WHERE u.activo IS TRUE AND r.nombre IN ('COLECTOR', 'COLECTOR_GENERAL')
                ORDER BY u.username, r.nombre
                """, rs -> {
            UUID id = rs.getObject("id", UUID.class);
            var anterior = resultado.get(id);
            var roles = new java.util.ArrayList<String>();
            if (anterior != null) roles.addAll(anterior.roles());
            roles.add(rs.getString("rol"));
            resultado.put(id, new Operador(id, rs.getString("username"), rs.getString("nombre"),
                    rs.getString("carnet"), rs.getString("calidad"), List.copyOf(roles)));
        });
        return List.copyOf(resultado.values());
    }

    public IdentidadOperacionService.Identidad resolver() {
        String valor = request.getHeader("X-Operador-Local");
        UUID id;
        try {
            id = UUID.fromString(valor);
            if (!id.toString().equals(valor)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw CobroException.invalid("operadorLocal", "Selecciona un operador de caja existente.");
        }
        var asignados = jdbc.queryForList("""
                SELECT r.nombre FROM usuario u
                JOIN usuario_rol ur ON ur.usuario_id = u.id JOIN rol r ON r.id = ur.rol_id
                WHERE u.id = ? AND u.activo IS TRUE
                  AND r.nombre IN ('COLECTOR', 'COLECTOR_GENERAL') ORDER BY r.nombre
                """, String.class, id);
        if (asignados.isEmpty()) throw CobroException.forbidden("El operador debe estar activo y tener un rol de caja.");
        return new IdentidadOperacionService.Identidad(id, asignados);
    }

    public record Operador(UUID id, String username, String nombre, String carnet, String calidad, List<String> roles) {}
}
