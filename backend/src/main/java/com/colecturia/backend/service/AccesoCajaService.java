package com.colecturia.backend.service;

import com.colecturia.backend.entity.TurnoCaja;
import com.colecturia.backend.exception.CobroException;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

/** Autorizacion de negocio usando la identidad y los roles del login existente. */
@Service
public class AccesoCajaService {
    private final IdentidadOperacionService identidades;

    public AccesoCajaService(IdentidadOperacionService identidades) {
        this.identidades = identidades;
    }

    public UUID exigirColector(Jwt token) {
        var actor = identidades.resolver(token);
        if (!actor.esColector()) {
            throw CobroException.forbidden("Se requiere el rol COLECTOR o COLECTOR_GENERAL y un usuario activo.");
        }
        return actor.usuarioId();
    }

    public UUID exigirColectorGeneral(Jwt token) {
        var actor = identidades.resolver(token);

        if (!actor.roles().contains("COLECTOR_GENERAL")) {
            throw CobroException.forbidden(
                    "Se requiere el rol COLECTOR_GENERAL para modificar el catálogo."
            );
        }

        return actor.usuarioId();
    }


    public void exigirPropietario(TurnoCaja turno, UUID usuarioId) {
        if (turno.getAbiertoPor() == null || !usuarioId.equals(turno.getAbiertoPor().getId())) {
            throw CobroException.forbidden("El turno de caja pertenece a otro usuario.");
        }
    }
}
