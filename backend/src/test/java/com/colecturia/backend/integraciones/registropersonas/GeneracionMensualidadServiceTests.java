package com.colecturia.backend.integraciones.registropersonas;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GeneracionMensualidadServiceTests {

    private JdbcTemplate jdbc;
    private RegistroPersonasService registroPersonas;
    private GeneracionMensualidadService servicio;

    private final UUID personaId = UUID.randomUUID();
    private final UUID arancelId = UUID.randomUUID();
    private final UUID obligacionId = UUID.randomUUID();

    private final YearMonth periodo = YearMonth.of(2026, 12);
    private final LocalDate vencimiento = LocalDate.of(2026, 12, 31);
    private final BigDecimal monto = new BigDecimal("25.00");
    private final String referencia = "MENSUALIDAD:2026-12";

    @BeforeEach
    void preparar() {

        jdbc = mock(JdbcTemplate.class);

        registroPersonas =
                mock(RegistroPersonasService.class);

        servicio = new GeneracionMensualidadService(
                jdbc,
                registroPersonas
        );
    }

    private void simularEstudiante(BigDecimal mensualidad) {

        when(registroPersonas.consultarPersona("EST-001"))
                .thenReturn(new PersonaExternaDto(
                        "EST-001",
                        "ACTIVO",
                        mensualidad,
                        "ESTUDIANTE",
                        new BigDecimal("8.5")
                ));

        when(jdbc.queryForList(
                anyString(),
                eq(UUID.class),
                eq("EST-001")
        )).thenReturn(List.of(personaId));
    }

    private void simularArancel() {

        when(jdbc.queryForList(
                anyString(),
                eq(UUID.class)
        )).thenReturn(List.of(arancelId));
    }

    private GeneracionMensualidadService.MensualidadResultado
    resultado(boolean creada) {

        return new GeneracionMensualidadService.MensualidadResultado(
                obligacionId,
                monto,
                "PENDIENTE",
                referencia,
                creada
        );
    }

    @Test
    void generarMensualidadCorrectamente() {

        simularEstudiante(monto);
        simularArancel();

        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                eq(referencia)
        )).thenReturn(List.of());

        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                eq(arancelId),
                eq(monto),
                eq(vencimiento),
                eq(referencia)
        )).thenReturn(List.of(resultado(true)));

        var respuesta = servicio.generarMensualidad(
                "EST-001",
                periodo,
                vencimiento
        );

        assertTrue(respuesta.creada());
        assertEquals(monto, respuesta.monto());
        assertEquals("PENDIENTE", respuesta.estado());
        assertEquals(referencia, respuesta.referencia());
    }

    @Test
    void recuperarMensualidadExistente() {

        simularEstudiante(monto);

        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                eq(referencia)
        )).thenReturn(List.of(resultado(false)));

        var respuesta = servicio.generarMensualidad(
                "EST-001",
                periodo,
                vencimiento
        );

        assertFalse(respuesta.creada());
        assertEquals(obligacionId, respuesta.obligacionId());

        verify(jdbc, never()).query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                any(UUID.class),
                any(BigDecimal.class),
                any(LocalDate.class),
                eq(referencia)
        );
    }

    @Test
    void recuperarMensualidadCreadaPorOtroNodo() {

        simularEstudiante(monto);
        simularArancel();

        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                eq(referencia)
        )).thenReturn(
                List.of(),
                List.of(resultado(false))
        );

        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                eq(arancelId),
                eq(monto),
                eq(vencimiento),
                eq(referencia)
        )).thenReturn(List.of());

        var respuesta = servicio.generarMensualidad(
                "EST-001",
                periodo,
                vencimiento
        );

        assertFalse(respuesta.creada());
        assertEquals(obligacionId, respuesta.obligacionId());
    }

    @Test
    void rechazarMensualidadNegativa() {

        simularEstudiante(new BigDecimal("-10.00"));

        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                eq(referencia)
        )).thenReturn(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> servicio.generarMensualidad(
                        "EST-001",
                        periodo,
                        vencimiento
                )
        );
    }

    @Test
    void rechazarPersonaNoRegistradaLocalmente() {

        simularEstudiante(monto);

        when(jdbc.queryForList(
                anyString(),
                eq(UUID.class),
                eq("EST-001")
        )).thenReturn(List.of());

        assertThrows(
                IllegalStateException.class,
                () -> servicio.generarMensualidad(
                        "EST-001",
                        periodo,
                        vencimiento
                )
        );
    }

    @Test
    void rechazarPeriodoInvalido() {

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.generarMensualidad(
                        "EST-001",
                        null,
                        vencimiento
                )
        );

        verifyNoInteractions(jdbc, registroPersonas);
    }

    @Test
    void noGenerarObligacionConMensualidadCero() {

        simularEstudiante(BigDecimal.ZERO);

        when(jdbc.query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                eq(referencia)
        )).thenReturn(List.of());

        var respuesta = servicio.generarMensualidad(
                "EST-001",
                periodo,
                vencimiento
        );

        assertFalse(respuesta.creada());

        assertNull(respuesta.obligacionId());

        assertEquals(
                new BigDecimal("0.00"),
                respuesta.monto()
        );

        assertEquals(
                "SIN_CUOTA",
                respuesta.estado()
        );

        verify(jdbc, never()).query(
                anyString(),
                ArgumentMatchers.<RowMapper<
                        GeneracionMensualidadService.MensualidadResultado>>any(),
                eq(personaId),
                any(UUID.class),
                any(BigDecimal.class),
                any(LocalDate.class),
                eq(referencia)
        );
    }

    @Test
    void noGenerarObligacionSiRegistroPersonasNoDisponible() {

        when(registroPersonas.consultarPersona("EST-001"))
                .thenThrow(
                        new org.springframework.web.client.ResourceAccessException(
                                "Registro de Personas no disponible"
                        )
                );

        assertThrows(
                org.springframework.web.client.ResourceAccessException.class,
                () -> servicio.generarMensualidad(
                        "EST-001",
                        periodo,
                        vencimiento
                )
        );

        verifyNoInteractions(jdbc);
    }

}