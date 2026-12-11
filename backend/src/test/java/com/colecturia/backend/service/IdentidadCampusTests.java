
package com.colecturia.backend.service;

import com.colecturia.backend.IdentidadCampusService;
import com.colecturia.backend.RolUsuarioService;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.repository.UsuarioRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;

class IdentidadCampusTests {

    private static final String ISSUER =
            "https://10.77.1.10:8444";

    private static final String SUBJECT =
            "usuario-institucional-prueba";

    private final UUID usuarioId = UUID.randomUUID();
    private final UUID personaId = UUID.randomUUID();

    private final IdentidadCampusService campus =
            mock(IdentidadCampusService.class);

    @SuppressWarnings("unchecked")
    private final ObjectProvider<IdentidadCampusService> proveedorCampus =
            mock(ObjectProvider.class);

    @SuppressWarnings("unchecked")
    private final ObjectProvider<OperadorLocalService> local =
            mock(ObjectProvider.class);

    private final IdentidadOperacionService servicio =
            new IdentidadOperacionService(
                    mock(RolUsuarioService.class),
                    local,
                    mock(UsuarioRepository.class),
                    proveedorCampus
            );

    @BeforeEach
    void preparar() {

        SecurityContextHolder.clearContext();

        when(proveedorCampus.getIfAvailable())
                .thenReturn(campus);
    }

    @AfterEach
    void limpiar() {

        SecurityContextHolder.clearContext();
    }

    private void iniciarSesion(String... roles) {

        OidcUser usuario = mock(OidcUser.class);

        OidcIdToken token = new OidcIdToken(
                "token-prueba",
                Instant.now(),
                Instant.now().plusSeconds(300),
                Map.of(
                        "iss", ISSUER,
                        "sub", SUBJECT
                )
        );

        when(usuario.getIdToken()).thenReturn(token);

        var autenticacion = new OAuth2AuthenticationToken(
                usuario,
                AuthorityUtils.createAuthorityList(roles),
                "campus"
        );

        SecurityContextHolder.getContext()
                .setAuthentication(autenticacion);
    }

    private void vincularUsuario(String... roles) {

        when(campus.consultarIdentidad(ISSUER, SUBJECT))
                .thenReturn(Optional.of(
                        new IdentidadCampusService.IdentidadLocal(
                                usuarioId,
                                personaId,
                                "usuario.prueba",
                                "Usuario de prueba",
                                List.of(roles)
                        )
                ));
    }

    @Test
    void permiteUsuarioCampusAutorizado() {

        iniciarSesion("ROLE_COLECTOR_GENERAL");

        vincularUsuario("COLECTOR_GENERAL");

        var identidad = servicio.resolver(null);

        assertThat(identidad.usuarioId())
                .isEqualTo(usuarioId);

        assertThat(identidad.roles())
                .containsExactly("COLECTOR_GENERAL");
    }

    @Test
    void rechazaUsuarioSinSesion() {

        assertThatThrownBy(() -> servicio.resolver(null))
                .isInstanceOf(CobroException.class);

        verifyNoInteractions(local);
    }

    @Test
    void rechazaUsuarioNoVinculadoOInactivo() {

        iniciarSesion("ROLE_COLECTOR");

        when(campus.consultarIdentidad(ISSUER, SUBJECT))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.resolver(null))
                .isInstanceOf(CobroException.class);

        verifyNoInteractions(local);
    }

    @Test
    void rechazaRolRevocadoEnBaseDeDatos() {

        iniciarSesion("ROLE_COLECTOR_GENERAL");

        vincularUsuario("ESTUDIANTE");

        assertThatThrownBy(() -> servicio.resolver(null))
                .isInstanceOf(CobroException.class);
    }

    @Test
    void permiteUnicamenteRolesCoincidentes() {

        iniciarSesion(
                "ROLE_COLECTOR",
                "ROLE_COLECTOR_GENERAL"
        );

        vincularUsuario("COLECTOR");

        var identidad = servicio.resolver(null);

        assertThat(identidad.roles())
                .containsExactly("COLECTOR");
    }

    @Test
    void rechazaRolesObsoletos() {

        iniciarSesion("ROLE_ADMIN_LOCAL");

        vincularUsuario("ADMIN_LOCAL");

        assertThatThrownBy(() -> servicio.resolver(null))
                .isInstanceOf(CobroException.class);
    }
}


