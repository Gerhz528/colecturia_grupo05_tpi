package com.colecturia.backend.service;

import com.colecturia.backend.RolUsuarioService;
import com.colecturia.backend.entity.TurnoCaja;
import com.colecturia.backend.entity.Usuario;
import com.colecturia.backend.exception.CobroException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.beans.factory.ObjectProvider;
import com.colecturia.backend.repository.UsuarioRepository;
import com.colecturia.backend.IdentidadCampusService;
import org.springframework.beans.factory.ObjectProvider;
import static org.mockito.Mockito.mock;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccesoCajaServiceTests {
    @SuppressWarnings("unchecked")
    private final ObjectProvider<IdentidadCampusService> campus =
            mock(ObjectProvider.class);
    private final RolUsuarioService roles = mock(RolUsuarioService.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<OperadorLocalService> local = mock(ObjectProvider.class);
    private final AccesoCajaService acceso = new AccesoCajaService(
            new IdentidadOperacionService(roles, local, mock(UsuarioRepository.class),campus));

    @Test
    void requiresJwtFromExistingLogin() {
        assertThatThrownBy(() -> acceso.exigirColector(null)).isInstanceOfSatisfying(CobroException.class,
                e -> assertThat(e.getStatus().value()).isEqualTo(401));
        verifyNoInteractions(roles);
    }

    @ParameterizedTest
    @ValueSource(strings = {"COLECTOR", "COLECTOR_GENERAL"})
    void acceptsOnlyActiveLocalCollectors(String rol) {
        UUID id = UUID.randomUUID();
        Jwt jwt = token(id.toString());
        when(roles.consultarRoles(jwt)).thenReturn(List.of(rol));
        assertThat(acceso.exigirColector(jwt)).isEqualTo(id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"MIEMBRO", "ADMIN_LOCAL", "SIN_ASIGNAR"})
    void otherRolesCannotOperateCashbox(String rol) {
        Jwt jwt = token(UUID.randomUUID().toString());
        when(roles.consultarRoles(jwt)).thenReturn(List.of(rol));
        assertThatThrownBy(() -> acceso.exigirColector(jwt)).isInstanceOfSatisfying(CobroException.class,
                e -> assertThat(e.getStatus().value()).isEqualTo(403));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sin-uuid", "1-1-1-1-1", "00000000-0000-0000-0000-00000000000X"})
    void identityUsesSameCanonicalUuidRuleAsLogin(String subject) {
        assertThatThrownBy(() -> acceso.exigirColector(token(subject))).isInstanceOf(CobroException.class);
        verifyNoInteractions(roles);
    }

    @Test
    void evenGeneralCollectorMustUseOwnTurn() {
        Usuario owner = new Usuario();
        // Usuario no expone setId: el id real se obtiene al persistir; aqui basta otra identidad.
        TurnoCaja turno = new TurnoCaja();
        turno.setAbiertoPor(owner);
        assertThatThrownBy(() -> acceso.exigirPropietario(turno, UUID.randomUUID()))
                .isInstanceOfSatisfying(CobroException.class, e -> assertThat(e.getStatus().value()).isEqualTo(403));
    }

    private Jwt token(String subject) {
        return Jwt.withTokenValue("sintetico").header("alg", "RS256").subject(subject).build();
    }
}
