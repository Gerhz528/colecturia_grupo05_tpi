package com.colecturia.backend.integraciones.biblioteca;

import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.integraciones.solvencia.IdentificadorPersonaResolver;
import com.colecturia.backend.integraciones.solvencia.IdentificadorPersonaResolver.PersonaResuelta;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MultaServiceTests {
    private JdbcTemplate jdbc;
    private IdentificadorPersonaResolver resolver;
    private MultaService service;
    private UUID personaId;
    private UUID arancelId;
    private UUID tarifaId;

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        resolver = mock(IdentificadorPersonaResolver.class);
        service = new MultaService(jdbc, resolver);
        personaId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        arancelId = UUID.fromString("22222222-2222-4222-8222-222222222222");
        tarifaId = UUID.fromString("33333333-3333-4333-8333-333333333333");
        when(resolver.resolver("MP22009"))
                .thenReturn(new PersonaResuelta(personaId, "MP22009", "ESTUDIANTE", true));
    }

    @Test
    void registraMultaCalculandoMontoConTarifaVigente() {
        RegistroMultaRequest req = new RegistroMultaRequest("MP22009", "ESTUDIANTE", 3, "LOAN-001");
        when(jdbc.queryForList(anyString(), eq("BIBLIOTECA:key-1"), eq("BIBLIOTECA:LOAN-001")))
                .thenReturn(List.of());
        when(jdbc.queryForList(anyString(), eq("Multa de biblioteca")))
                .thenReturn(List.of(Map.of("id", arancelId)));
        when(jdbc.queryForList(anyString(), eq(arancelId), any(LocalDate.class), any(LocalDate.class), eq("ESTUDIANTE")))
                .thenReturn(List.of(Map.of("id", tarifaId, "monto", new BigDecimal("2.50"))));
        when(jdbc.update(anyString(), any(), eq(personaId), eq(arancelId), eq(tarifaId),
                eq(new BigDecimal("7.50")), any(LocalDate.class), eq("BIBLIOTECA:LOAN-001"),
                eq(3), eq("BIBLIOTECA:key-1"), anyString()))
                .thenReturn(1);

        var res = service.registrarMulta(req, "key-1");

        assertThat(res.repetida()).isFalse();
        assertThat(res.multa().fine_id()).isNotNull();
        assertThat(res.multa().monto()).isEqualByComparingTo("7.50");
        assertThat(res.multa().estado()).isEqualTo("PENDIENTE");
    }

    @Test
    void rechazaSinIdempotencyKey() {
        RegistroMultaRequest req = new RegistroMultaRequest("MP22009", "ESTUDIANTE", 3, "LOAN-001");
        assertThatThrownBy(() -> service.registrarMulta(req, "  "))
                .isInstanceOf(CobroException.class)
                .satisfies(ex -> assertThat(((CobroException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void reintentoConMismaClaveYDatosDevuelveRespuestaOriginal() {
        RegistroMultaRequest req = new RegistroMultaRequest("MP22009", "ESTUDIANTE", 3, "LOAN-001");
        UUID existenteId = UUID.fromString("44444444-4444-4444-8444-444444444444");

        // Primero obtenemos la huella real mediante un registro previo en otro mock o comprobando conflicto vs replay
        when(jdbc.queryForList(anyString(), eq("BIBLIOTECA:key-1"), eq("BIBLIOTECA:LOAN-001")))
                .thenReturn(List.of(Map.of(
                        "id", existenteId,
                        "monto", new BigDecimal("7.50"),
                        "estado", "PAGADA",
                        "idempotency_key", "BIBLIOTECA:key-1",
                        "huella_solicitud", huellaEsperada("MP22009", "ESTUDIANTE", 3, "LOAN-001"),
                        "referencia_origen", "BIBLIOTECA:LOAN-001"
                )));

        var res = service.registrarMulta(req, "key-1");

        assertThat(res.repetida()).isTrue();
        assertThat(res.multa().fine_id()).isEqualTo(existenteId);
        assertThat(res.multa().monto()).isEqualByComparingTo("7.50");
        assertThat(res.multa().estado()).isEqualTo("PAGADA");
    }

    @Test
    void rechazaMismaClaveConDatosDistintosYMismaReferenciaConOtraClave() {
        RegistroMultaRequest req = new RegistroMultaRequest("MP22009", "ESTUDIANTE", 4, "LOAN-001");
        UUID existenteId = UUID.fromString("44444444-4444-4444-8444-444444444444");

        when(jdbc.queryForList(anyString(), eq("BIBLIOTECA:key-1"), eq("BIBLIOTECA:LOAN-001")))
                .thenReturn(List.of(Map.of(
                        "id", existenteId,
                        "monto", new BigDecimal("7.50"),
                        "estado", "PENDIENTE",
                        "idempotency_key", "BIBLIOTECA:key-1",
                        "huella_solicitud", huellaEsperada("MP22009", "ESTUDIANTE", 3, "LOAN-001"),
                        "referencia_origen", "BIBLIOTECA:LOAN-001"
                )));

        assertThatThrownBy(() -> service.registrarMulta(req, "key-1"))
                .isInstanceOf(CobroException.class)
                .satisfies(ex -> assertThat(((CobroException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

        when(jdbc.queryForList(anyString(), eq("BIBLIOTECA:key-2"), eq("BIBLIOTECA:LOAN-001")))
                .thenReturn(List.of(Map.of(
                        "id", existenteId,
                        "monto", new BigDecimal("7.50"),
                        "estado", "PENDIENTE",
                        "idempotency_key", "BIBLIOTECA:key-1",
                        "huella_solicitud", huellaEsperada("MP22009", "ESTUDIANTE", 3, "LOAN-001"),
                        "referencia_origen", "BIBLIOTECA:LOAN-001"
                )));

        assertThatThrownBy(() -> service.registrarMulta(
                new RegistroMultaRequest("MP22009", "ESTUDIANTE", 3, "LOAN-001"), "key-2"))
                .isInstanceOf(CobroException.class)
                .satisfies(ex -> assertThat(((CobroException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void manejaConflictoConcurrenteCuandoInsertDevuelveCero() {
        RegistroMultaRequest req = new RegistroMultaRequest("MP22009", "ESTUDIANTE", 3, "LOAN-001");
        UUID existenteId = UUID.fromString("44444444-4444-4444-8444-444444444444");

        when(jdbc.queryForList(anyString(), eq("BIBLIOTECA:key-1"), eq("BIBLIOTECA:LOAN-001")))
                .thenReturn(List.of())
                .thenReturn(List.of(Map.of(
                        "id", existenteId,
                        "monto", new BigDecimal("7.50"),
                        "estado", "PENDIENTE",
                        "idempotency_key", "BIBLIOTECA:key-1",
                        "huella_solicitud", huellaEsperada("MP22009", "ESTUDIANTE", 3, "LOAN-001"),
                        "referencia_origen", "BIBLIOTECA:LOAN-001"
                )));
        when(jdbc.queryForList(anyString(), eq("Multa de biblioteca")))
                .thenReturn(List.of(Map.of("id", arancelId)));
        when(jdbc.queryForList(anyString(), eq(arancelId), any(LocalDate.class), any(LocalDate.class), eq("ESTUDIANTE")))
                .thenReturn(List.of(Map.of("id", tarifaId, "monto", new BigDecimal("2.50"))));
        when(jdbc.update(anyString(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(0);

        var res = service.registrarMulta(req, "key-1");

        assertThat(res.repetida()).isTrue();
        assertThat(res.multa().fine_id()).isEqualTo(existenteId);
    }


    @Test
    void fallaSiNoExisteTarifaVigente() {

        RegistroMultaRequest req =
                new RegistroMultaRequest(
                        "MP22009",
                        "ESTUDIANTE",
                        2,
                        "LOAN-002"
                );

        when(jdbc.queryForList(
                anyString(),
                eq("BIBLIOTECA:key-2"),
                eq("BIBLIOTECA:LOAN-002")
        )).thenReturn(List.of());

        when(jdbc.queryForList(
                anyString(),
                eq("Multa de biblioteca")
        )).thenReturn(
                List.of(Map.of("id", arancelId))
        );

        when(jdbc.queryForList(
                anyString(),
                eq(arancelId),
                any(LocalDate.class),
                any(LocalDate.class),
                eq("ESTUDIANTE")
        )).thenReturn(List.of());

        assertThatThrownBy(
                () -> service.registrarMulta(req, "key-2")
        )
                .isInstanceOf(CobroException.class)
                .satisfies(ex ->
                        assertThat(((CobroException) ex).getStatus())
                                .isEqualTo(HttpStatus.NOT_FOUND)
                );
    }

    private static String huellaEsperada(String identificador, String calidad, int dias, String referencia) {
        try {
            String contenido = String.join("|", identificador.toUpperCase(), calidad.toUpperCase(),
                    Integer.toString(dias), referencia);
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(contenido.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Test
    void rechazaCalidadIncorrecta() {

        RegistroMultaRequest req =
                new RegistroMultaRequest(
                        "MP22009",
                        "DOCENTE",
                        3,
                        "LOAN-003"
                );

        when(jdbc.queryForList(
                anyString(),
                eq("BIBLIOTECA:key-3"),
                eq("BIBLIOTECA:LOAN-003")
        )).thenReturn(List.of());

        assertThatThrownBy(
                () -> service.registrarMulta(req, "key-3")
        )
                .isInstanceOf(CobroException.class)
                .satisfies(ex ->
                        assertThat(((CobroException) ex).getStatus())
                                .isEqualTo(HttpStatus.BAD_REQUEST)
                );
    }

    @Test
    void rechazaTitularInactivo() {

        RegistroMultaRequest req =
                new RegistroMultaRequest(
                        "MP22009",
                        "ESTUDIANTE",
                        3,
                        "LOAN-004"
                );

        when(resolver.resolver("MP22009"))
                .thenReturn(new PersonaResuelta(
                        personaId,
                        "MP22009",
                        "ESTUDIANTE",
                        false
                ));

        when(jdbc.queryForList(
                anyString(),
                eq("BIBLIOTECA:key-4"),
                eq("BIBLIOTECA:LOAN-004")
        )).thenReturn(List.of());

        assertThatThrownBy(
                () -> service.registrarMulta(req, "key-4")
        )
                .isInstanceOf(CobroException.class)
                .satisfies(ex ->
                        assertThat(((CobroException) ex).getStatus())
                                .isEqualTo(HttpStatus.CONFLICT)
                );
    }


}
