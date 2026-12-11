package com.colecturia.backend.service;

import com.colecturia.backend.RolUsuarioService;
import com.colecturia.backend.entity.Usuario;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.repository.UsuarioRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.oauth2.jwt.Jwt;
import com.colecturia.backend.IdentidadCampusService;
import org.springframework.beans.factory.ObjectProvider;
import static org.mockito.Mockito.mock;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class IdentidadOperacionServiceTests {
    @SuppressWarnings("unchecked")
    private final ObjectProvider<IdentidadCampusService> campus =
            mock(ObjectProvider.class);
    final RolUsuarioService roles=mock(RolUsuarioService.class);
    @SuppressWarnings("unchecked") final ObjectProvider<OperadorLocalService> local=mock(ObjectProvider.class);
    final UsuarioRepository usuarios=mock(UsuarioRepository.class);
    final IdentidadOperacionService service=new IdentidadOperacionService(roles,local,usuarios,campus);

    @Test void absentLocalAdapterStillRequiresRealLogin() {
        assertThatThrownBy(() -> service.resolver(null)).isInstanceOfSatisfying(CobroException.class,e -> assertThat(e.getStatus().value()).isEqualTo(401));
    }
    @Test void localModeUsesExplicitExistingOperatorWithoutCreatingJwt() {
        var adaptador=mock(OperadorLocalService.class); var actor=new IdentidadOperacionService.Identidad(UUID.randomUUID(),List.of("COLECTOR"));
        when(local.getIfAvailable()).thenReturn(adaptador); when(adaptador.resolver()).thenReturn(actor);
        assertThat(service.resolver(null)).isEqualTo(actor); verifyNoInteractions(roles);
    }
    @Test void realJwtUsesExistingRoleService() {
        UUID id=UUID.randomUUID(); Jwt jwt=Jwt.withTokenValue("local-rsa-test").header("alg","RS256").subject(id.toString()).build();
        when(roles.consultarRoles(jwt)).thenReturn(List.of("MIEMBRO"));
        assertThat(service.resolver(jwt).usuarioId()).isEqualTo(id); verifyNoInteractions(local);
    }
    @Test void membersCanReadOnlyTheirOwnAccountAndMustBeActive() {
        UUID id=UUID.randomUUID(), persona=UUID.randomUUID(); var usuario=new Usuario(); usuario.setPersonaId(persona);
        when(usuarios.findById(id)).thenReturn(Optional.of(usuario));
        var actor=new IdentidadOperacionService.Identidad(id,List.of("ESTUDIANTE"));
        assertThatCode(() -> service.exigirAccesoPersona(actor,persona)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.exigirAccesoPersona(actor,UUID.randomUUID())).isInstanceOf(CobroException.class);
        usuario.setActivo(false);
        assertThatThrownBy(() -> service.exigirAccesoPersona(actor,persona)).isInstanceOf(CobroException.class);
    }
}
