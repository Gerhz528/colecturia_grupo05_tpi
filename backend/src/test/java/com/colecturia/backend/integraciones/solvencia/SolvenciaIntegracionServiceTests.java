package com.colecturia.backend.integraciones.solvencia;

import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.integraciones.solvencia.IdentificadorPersonaResolver.PersonaResuelta;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SolvenciaIntegracionServiceTests {
    private JdbcTemplate jdbc;
    private IdentificadorPersonaResolver resolver;
    private SolvenciaIntegracionService service;
    private UUID personaId;

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        resolver = mock(IdentificadorPersonaResolver.class);
        service = new SolvenciaIntegracionService(jdbc, resolver);
        personaId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        when(resolver.resolver("MP22009"))
                .thenReturn(new PersonaResuelta(personaId, "MP22009", "ESTUDIANTE", true));
    }

    @Test
    void personaSinObligacionesPendientesEsSolvente() {
        when(jdbc.queryForList(anyString(), eq(personaId))).thenReturn(List.of());

        SolvenciaIntegracionResponse res = service.consultarSolvencia("MP22009", null);

        assertThat(res.solvente()).isTrue();
        assertThat(res.totalDeuda()).isEqualByComparingTo("0.00");
        assertThat(res.rubros()).isEmpty();
    }

    @Test
    void solvenciaGeneralIncluyeTodosLosRubrosYMapeaNombresIntegrados() {
        when(jdbc.queryForList(anyString(), eq(personaId))).thenReturn(List.of(
                Map.of("arancel_nombre", "Derecho de carnet", "monto", new BigDecimal("5.00"), "estado", "PENDIENTE"),
                Map.of("arancel_nombre", "Matricula", "monto", new BigDecimal("10.00"), "estado", "PENDIENTE"),
                Map.of("arancel_nombre", "Mensualidad", "monto", new BigDecimal("25.50"), "estado", "PENDIENTE"),
                Map.of("arancel_nombre", "Multa de biblioteca", "monto", new BigDecimal("7.50"), "estado", "PENDIENTE")
        ));

        SolvenciaIntegracionResponse res = service.consultarSolvencia("MP22009", List.of("GENERAL"));

        assertThat(res.solvente()).isFalse();
        assertThat(res.totalDeuda()).isEqualByComparingTo("48.00");
        assertThat(res.rubros()).extracting(SolvenciaIntegracionResponse.RubroSolvenciaDto::concepto)
                .containsExactly("CARNET", "MATRICULA", "MENSUALIDAD", "MULTA_BIBLIOTECA");
    }

    @Test
    void filtraPorUnSoloConceptoYPorVariosConceptosParaRegistroPersonas() {
        when(jdbc.queryForList(anyString(), eq(personaId))).thenReturn(List.of(
                Map.of("arancel_nombre", "Derecho de carnet", "monto", new BigDecimal("5.00"), "estado", "PENDIENTE"),
                Map.of("arancel_nombre", "Matrícula", "monto", new BigDecimal("10.00"), "estado", "PENDIENTE"),
                Map.of("arancel_nombre", "Mensualidad", "monto", new BigDecimal("20.00"), "estado", "PENDIENTE"),
                Map.of("arancel_nombre", "Multa de biblioteca", "monto", new BigDecimal("7.50"), "estado", "PENDIENTE")
        ));

        SolvenciaIntegracionResponse soloMatricula = service.consultarSolvencia("MP22009", List.of("MATRICULA"));
        assertThat(soloMatricula.solvente()).isFalse();
        assertThat(soloMatricula.totalDeuda()).isEqualByComparingTo("10.00");
        assertThat(soloMatricula.rubros()).hasSize(1);
        assertThat(soloMatricula.rubros().get(0).concepto()).isEqualTo("MATRICULA");

        SolvenciaIntegracionResponse registroPersonas = service.consultarSolvencia(
                "MP22009", List.of("MATRICULA,MENSUALIDAD,MULTA_BIBLIOTECA"));
        assertThat(registroPersonas.solvente()).isFalse();
        assertThat(registroPersonas.totalDeuda()).isEqualByComparingTo("37.50");
        assertThat(registroPersonas.rubros()).extracting(SolvenciaIntegracionResponse.RubroSolvenciaDto::concepto)
                .containsExactly("MATRICULA", "MENSUALIDAD", "MULTA_BIBLIOTECA");

        SolvenciaIntegracionResponse multiParam = service.consultarSolvencia(
                "MP22009", List.of("MATRICULA", "MULTA_BIBLIOTECA"));
        assertThat(multiParam.totalDeuda()).isEqualByComparingTo("17.50");
    }

    @Test
    void conceptoDesconocidoNoSeInterpretaComoSolvente() {
        assertThatThrownBy(() -> service.consultarSolvencia("MP22009", List.of("DESCONOCIDO")))
                .isInstanceOf(CobroException.class)
                .satisfies(ex -> assertThat(((CobroException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> service.consultarSolvencia("MP22009", List.of("GENERAL,MATRICULA")))
                .isInstanceOf(CobroException.class)
                .satisfies(ex -> assertThat(((CobroException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verifyNoInteractions(jdbc);
    }

    @Test
    void personaInexistenteYErrorBaseDatosNoSeInterpretanComoSolventes() {
        when(resolver.resolver("NO-EXISTE")).thenThrow(CobroException.notFound("Persona no encontrada."));
        assertThatThrownBy(() -> service.consultarSolvencia("NO-EXISTE", null))
                .isInstanceOf(CobroException.class)
                .satisfies(ex -> assertThat(((CobroException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        when(jdbc.queryForList(anyString(), eq(personaId)))
                .thenThrow(new DataAccessResourceFailureException("BD caída"));
        assertThatThrownBy(() -> service.consultarSolvencia("MP22009", null))
                .isInstanceOf(DataAccessResourceFailureException.class);
    }

    @Test
    void registroPersonasEstudianteSolvente() {

        when(jdbc.queryForList(anyString(), eq(personaId)))
                .thenReturn(List.of());

        var respuesta = service.consultarParaRegistroPersonas(
                "MP22009",
                "ESTUDIANTE",
                "EMISION"
        );

        assertThat(respuesta.solvente()).isTrue();

        assertThat(respuesta.totalDeuda())
                .isEqualByComparingTo("0.00");

        assertThat(respuesta.rubros()).isEmpty();
    }

    @Test
    void registroPersonasEstudianteInsolvente() {

        when(jdbc.queryForList(anyString(), eq(personaId)))
                .thenReturn(List.of(
                        Map.of(
                                "arancel_nombre", "Mensualidad",
                                "monto", new BigDecimal("25.00"),
                                "estado", "PENDIENTE"
                        )
                ));

        var respuesta = service.consultarParaRegistroPersonas(
                "MP22009",
                "ESTUDIANTE",
                "RENOVACION"
        );

        assertThat(respuesta.solvente()).isFalse();

        assertThat(respuesta.totalDeuda())
                .isEqualByComparingTo("25.00");

        assertThat(respuesta.rubros()).hasSize(1);

        assertThat(respuesta.rubros().get(0).concepto())
                .isEqualTo("MENSUALIDAD");
    }

    @Test
    void registroPersonasRechazaCalidadIncorrecta() {

        assertThatThrownBy(() ->
                service.consultarParaRegistroPersonas(
                        "MP22009",
                        "DOCENTE",
                        "EMISION"
                ))
                .isInstanceOf(CobroException.class)
                .satisfies(ex ->
                        assertThat(((CobroException) ex).getStatus())
                                .isEqualTo(HttpStatus.BAD_REQUEST)
                );

        verifyNoInteractions(jdbc);
    }

    @Test
    void registroPersonasRechazaRolInvalido() {

        assertThatThrownBy(() ->
                service.consultarParaRegistroPersonas(
                        "MP22009",
                        "COLECTOR",
                        "EMISION"
                ))
                .isInstanceOf(CobroException.class)
                .satisfies(ex ->
                        assertThat(((CobroException) ex).getStatus())
                                .isEqualTo(HttpStatus.BAD_REQUEST)
                );

        verifyNoInteractions(jdbc);
    }

    @Test
    void registroPersonasRechazaTramiteInvalido() {

        assertThatThrownBy(() ->
                service.consultarParaRegistroPersonas(
                        "MP22009",
                        "ESTUDIANTE",
                        "DESCONOCIDO"
                ))
                .isInstanceOf(CobroException.class)
                .satisfies(ex ->
                        assertThat(((CobroException) ex).getStatus())
                                .isEqualTo(HttpStatus.BAD_REQUEST)
                );

        verifyNoInteractions(jdbc);
    }

    @Test
    void registroPersonasRechazaPersonaInexistente() {

        when(resolver.resolver("NO-EXISTE"))
                .thenThrow(
                        CobroException.notFound(
                                "Persona no encontrada."
                        )
                );

        assertThatThrownBy(() ->
                service.consultarParaRegistroPersonas(
                        "NO-EXISTE",
                        "ESTUDIANTE",
                        "EMISION"
                ))
                .isInstanceOf(CobroException.class)
                .satisfies(ex ->
                        assertThat(((CobroException) ex).getStatus())
                                .isEqualTo(HttpStatus.NOT_FOUND)
                );

        verifyNoInteractions(jdbc);
    }

    @Test
    void registroPersonasNoConcedeSolvenciaSiFallaBD() {

        when(jdbc.queryForList(anyString(), eq(personaId)))
                .thenThrow(
                        new DataAccessResourceFailureException(
                                "Base de datos no disponible"
                        )
                );

        assertThatThrownBy(() ->
                service.consultarParaRegistroPersonas(
                        "MP22009",
                        "ESTUDIANTE",
                        "EMISION"
                ))
                .isInstanceOf(
                        DataAccessResourceFailureException.class
                );
    }

}
