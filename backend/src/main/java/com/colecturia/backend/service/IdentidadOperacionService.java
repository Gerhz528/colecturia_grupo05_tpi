
package com.colecturia.backend.service;

import com.colecturia.backend.IdentidadCampusService;
import com.colecturia.backend.RolUsuarioService;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.repository.UsuarioRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
public class IdentidadOperacionService {

    private static final Set<String> ROLES_PERMITIDOS = Set.of(
            "COLECTOR",
            "COLECTOR_GENERAL",
            "ESTUDIANTE",
            "DOCENTE"
    );

    private final RolUsuarioService roles;
    private final ObjectProvider<OperadorLocalService> local;
    private final UsuarioRepository usuarios;
    private final ObjectProvider<IdentidadCampusService> campus;

    public IdentidadOperacionService(
            RolUsuarioService roles,
            ObjectProvider<OperadorLocalService> local,
            UsuarioRepository usuarios,
            ObjectProvider<IdentidadCampusService> campus
    ) {
        this.roles = roles;
        this.local = local;
        this.usuarios = usuarios;
        this.campus = campus;
    }

    public Identidad resolver(Jwt token) {

        // 1. Autenticacion institucional Campus
        var servicioCampus = campus.getIfAvailable();

        if (servicioCampus != null) {
            return resolverCampus(servicioCampus);
        }

        // 2. Modo de desarrollo local
        if (token == null) {

            var operador = local.getIfAvailable();

            if (operador != null) {
                return operador.resolver();
            }

            throw CobroException.unauthenticated();
        }

        // 3. Autenticacion anterior mediante JWT
        UUID id;

        try {
            id = UUID.fromString(token.getSubject());

            if (!id.toString().equals(token.getSubject())) {
                throw new IllegalArgumentException();
            }

        } catch (IllegalArgumentException | NullPointerException ex) {

            throw CobroException.forbidden(
                    "La identidad no corresponde a un usuario local valido."
            );
        }

        return new Identidad(
                id,
                roles.consultarRoles(token)
        );
    }

    private Identidad resolverCampus(
            IdentidadCampusService servicioCampus
    ) {

        var autenticacion = SecurityContextHolder
                .getContext()
                .getAuthentication();

        if (!(autenticacion instanceof OAuth2AuthenticationToken oauth)
                || !oauth.isAuthenticated()
                || !"campus".equals(
                oauth.getAuthorizedClientRegistrationId()
        )
                || !(oauth.getPrincipal() instanceof OidcUser usuario)) {

            throw CobroException.unauthenticated();
        }

        var token = usuario.getIdToken();

        String issuer = token.getIssuer().toString();
        String subject = token.getSubject();

        var identidad = servicioCampus
                .consultarIdentidad(issuer, subject)
                .orElseThrow(() -> CobroException.forbidden(
                        "El usuario institucional no esta vinculado o esta inactivo."
                ));

        // Roles autorizados durante el inicio de sesion
        var rolesSesion = oauth.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .filter(rol -> rol.startsWith("ROLE_"))
                .map(rol -> rol.substring(5))
                .toList();

        // Interseccion con los roles locales vigentes
        var rolesEfectivos = identidad.roles()
                .stream()
                .filter(ROLES_PERMITIDOS::contains)
                .filter(rolesSesion::contains)
                .distinct()
                .toList();

        if (rolesEfectivos.isEmpty()) {

            throw CobroException.forbidden(
                    "El usuario no posee permisos vigentes en Colecturia."
            );
        }

        return new Identidad(
                identidad.usuarioId(),
                rolesEfectivos
        );
    }

    public void exigirAccesoPersona(
            Identidad actor,
            UUID personaId
    ) {

        if (actor.esColector()) {
            return;
        }

        if (actor.roles().contains("ESTUDIANTE")
                || actor.roles().contains("DOCENTE")) {

            var usuario = usuarios.findById(
                    actor.usuarioId()
            );

            if (usuario.isPresent()
                    && Boolean.TRUE.equals(usuario.get().getActivo())
                    && personaId.equals(usuario.get().getPersonaId())) {

                return;
            }
        }

        throw CobroException.forbidden(
                "Solo puedes consultar tu propia cuenta o tener un rol de caja."
        );
    }

    public record Identidad(
            UUID usuarioId,
            List<String> roles
    ) {

        public Identidad {
            roles = List.copyOf(roles);
        }

        public boolean esColector() {

            return roles.contains("COLECTOR")
                    || roles.contains("COLECTOR_GENERAL");
        }
    }
}

