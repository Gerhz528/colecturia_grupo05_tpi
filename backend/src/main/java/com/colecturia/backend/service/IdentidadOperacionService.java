package com.colecturia.backend.service;

import com.colecturia.backend.RolUsuarioService;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.repository.UsuarioRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

/**
 * Resuelve al actor de la operacion sin fabricar tokens ni alterar el login
 * OIDC.
 */
@Service
public class IdentidadOperacionService {
    private final RolUsuarioService roles;
    private final ObjectProvider<OperadorLocalService> local;
    private final UsuarioRepository usuarios;

    public IdentidadOperacionService(RolUsuarioService roles, ObjectProvider<OperadorLocalService> local,
            UsuarioRepository usuarios) {
        this.roles = roles;
        this.local = local;
        this.usuarios = usuarios;
    }

    public Identidad resolver(Jwt token) {
        if (token == null) {
            var operador = local.getIfAvailable();
            if (operador != null)
                return operador.resolver();
            throw CobroException.unauthenticated();
        }
        UUID id;
        try {
            id = UUID.fromString(token.getSubject());
            if (!id.toString().equals(token.getSubject()))
                throw new IllegalArgumentException();
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw CobroException.forbidden("La identidad no corresponde a un usuario local valido.");
        }
        return new Identidad(id, roles.consultarRoles(token));
    }

    public void exigirAccesoPersona(Identidad actor, UUID personaId) {
        if (actor.esColector())
            return;
        if (actor.roles().contains("ESTUDIANTE") || actor.roles().contains("DOCENTE")) { // CAMBIO
            var usuario = usuarios.findById(actor.usuarioId());
            if (usuario.isPresent() && Boolean.TRUE.equals(usuario.get().getActivo())
                    && personaId.equals(usuario.get().getPersonaId()))
                return;
        }
        throw CobroException.forbidden("Solo puedes consultar tu propia cuenta o tener un rol de caja.");
    }

    public record Identidad(UUID usuarioId, List<String> roles) {
        public Identidad {
            roles = List.copyOf(roles);
        }

        public boolean esColector() {
            return roles.contains("COLECTOR") || roles.contains("COLECTOR_GENERAL");
        }
    }
}
