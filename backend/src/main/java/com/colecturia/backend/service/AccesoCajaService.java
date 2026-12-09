package com.colecturia.backend.service;

import com.colecturia.backend.RolUsuarioService;
import com.colecturia.backend.entity.TurnoCaja;
import com.colecturia.backend.exception.CobroException;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

/** Autorizacion de negocio usando la identidad y los roles del login existente. */
@Service
public class AccesoCajaService {
    private final RolUsuarioService roles;

    public AccesoCajaService(RolUsuarioService roles) {
        this.roles = roles;
    }

    public UUID exigirColector(Jwt token) {
        if (token == null) {
            throw CobroException.unauthenticated();
        }
        UUID usuarioId;
        try {
            usuarioId = UUID.fromString(token.getSubject());
            if (!usuarioId.toString().equals(token.getSubject())) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw CobroException.forbidden("La identidad no corresponde a un usuario local valido.");
        }
        var asignados = roles.consultarRoles(token);
        if (!asignados.contains("COLECTOR") && !asignados.contains("COLECTOR_GENERAL")) {
            throw CobroException.forbidden("Se requiere el rol COLECTOR o COLECTOR_GENERAL y un usuario activo.");
        }
        return usuarioId;
    }

    public void exigirPropietario(TurnoCaja turno, UUID usuarioId) {
        if (turno.getAbiertoPor() == null || !usuarioId.equals(turno.getAbiertoPor().getId())) {
            throw CobroException.forbidden("El turno de caja pertenece a otro usuario.");
        }
    }
}
