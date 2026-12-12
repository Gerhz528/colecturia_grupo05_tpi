package com.colecturia.backend.integraciones.registropersonas;

import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.service.AccesoCajaService;
import com.colecturia.backend.service.AuditoriaCajaService;
import com.colecturia.backend.service.IdentidadOperacionService;
import com.colecturia.backend.integraciones.solvencia.IdentificadorPersonaResolver;
import com.colecturia.backend.integraciones.solvencia.IdentificadorPersonaResolver.PersonaResuelta;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MensualidadOperacionServiceTests {

    private IdentidadOperacionService identidades;
    private AuditoriaCajaService auditoria;
    private RegistroPersonasService registroPersonas;
    private GeneracionMensualidadService generacion;
    private IdentificadorPersonaResolver resolver;

    private MensualidadOperacionService servicio;

    private final UUID usuarioId = UUID.randomUUID();
    private final UUID personaId = UUID.randomUUID();
    private final UUID obligacionId = UUID.randomUUID();

    private final String carnet = "ST24001";

    private final BigDecimal monto =
            new BigDecimal("25.00");

    private final ZoneId zona =
            ZoneId.of("America/El_Salvador");

    private final YearMonth periodo =
            YearMonth.now(zona);

    private final LocalDate vencimiento =
            periodo.atEndOfMonth();

    @BeforeEach
    void preparar() {

        identidades = mock(IdentidadOperacionService.class);
        auditoria = mock(AuditoriaCajaService.class);
        registroPersonas = mock(RegistroPersonasService.class);
        generacion = mock(GeneracionMensualidadService.class);
        resolver = mock(IdentificadorPersonaResolver.class);

        AccesoCajaService acceso =
                new AccesoCajaService(identidades);

        servicio = new MensualidadOperacionService(
                acceso,
                auditoria,
                registroPersonas,
                generacion,
                resolver
        );
    }

    private void simularRol(String rol) {

        when(identidades.resolver(null))
                .thenReturn(
                        new IdentidadOperacionService.Identidad(
                                usuarioId,
                                List.of(rol)
                        )
                );
    }

    private void simularEstudiante() {

        when(resolver.resolver(carnet))
                .thenReturn(new PersonaResuelta(
                        personaId,
                        carnet,
                        "ESTUDIANTE",
                        true
                ));
    }

    private void simularGeneracion(boolean creada) {

        when(generacion.generarMensualidad(
                carnet,
                periodo,
                vencimiento
        )).thenReturn(
                new GeneracionMensualidadService.MensualidadResultado(
                        obligacionId,
                        monto,
                        "PENDIENTE",
                        "MENSUALIDAD:" + periodo,
                        creada
                )
        );
    }

    @Test
    void colectorPuedeConsultarCuota() {

        simularRol("COLECTOR");
        simularEstudiante();

        when(registroPersonas.consultarMensualidad(carnet))
                .thenReturn(monto);

        var respuesta = servicio.consultarCuota(
                carnet,
                null
        );

        assertEquals(carnet, respuesta.identificador());
        assertEquals(monto, respuesta.cuotaMensual());
        assertTrue(respuesta.requierePago());

        verifyNoInteractions(generacion, auditoria);
    }

    @Test
    void colectorGeneralPuedeGenerarMensualidad() {

        simularRol("COLECTOR_GENERAL");
        simularEstudiante();
        simularGeneracion(true);

        var respuesta = servicio.generarMensualidad(
                carnet,
                periodo,
                vencimiento,
                null
        );

        assertTrue(respuesta.creada());
        assertEquals(obligacionId, respuesta.obligacionId());

        verify(auditoria).registrar(
                usuarioId,
                "GENERACION_MENSUALIDAD",
                "obligacion",
                obligacionId,
                Map.of(
                        "identificador", carnet,
                        "periodo", periodo.toString(),
                        "monto", monto,
                        "fechaVencimiento", vencimiento.toString()
                )
        );
    }

    @Test
    void colectorPuedeGenerarMensualidad() {

        simularRol("COLECTOR");
        simularEstudiante();
        simularGeneracion(true);

        var respuesta = servicio.generarMensualidad(
                carnet,
                periodo,
                vencimiento,
                null
        );

        assertTrue(respuesta.creada());

        verify(auditoria).registrar(
                eq(usuarioId),
                eq("GENERACION_MENSUALIDAD"),
                eq("obligacion"),
                eq(obligacionId),
                anyMap()
        );
    }

    @Test
    void estudianteNoPuedeGenerarMensualidad() {

        simularRol("ESTUDIANTE");

        CobroException error = assertThrows(
                CobroException.class,
                () -> servicio.generarMensualidad(
                        carnet,
                        periodo,
                        vencimiento,
                        null
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                error.getStatus()
        );

        verifyNoInteractions(
                resolver,
                registroPersonas,
                generacion,
                auditoria
        );
    }

    @Test
    void mensualidadExistenteNoGeneraOtraAuditoria() {

        simularRol("COLECTOR");
        simularEstudiante();
        simularGeneracion(false);

        var respuesta = servicio.generarMensualidad(
                carnet,
                periodo,
                vencimiento,
                null
        );

        assertFalse(respuesta.creada());
        assertEquals(obligacionId, respuesta.obligacionId());

        verifyNoInteractions(auditoria);
    }

    @Test
    void cuotaCeroNoGeneraAuditoria() {

        simularRol("COLECTOR");
        simularEstudiante();

        when(generacion.generarMensualidad(
                carnet,
                periodo,
                vencimiento
        )).thenReturn(
                new GeneracionMensualidadService.MensualidadResultado(
                        null,
                        new BigDecimal("0.00"),
                        "SIN_CUOTA",
                        "MENSUALIDAD:" + periodo,
                        false
                )
        );

        var respuesta = servicio.generarMensualidad(
                carnet,
                periodo,
                vencimiento,
                null
        );

        assertFalse(respuesta.creada());
        assertNull(respuesta.obligacionId());
        assertEquals("SIN_CUOTA", respuesta.estado());

        verifyNoInteractions(auditoria);
    }

    @Test
    void rechazarPeriodoAnterior() {

        simularRol("COLECTOR");

        assertThrows(
                CobroException.class,
                () -> servicio.generarMensualidad(
                        carnet,
                        periodo.minusMonths(1),
                        vencimiento,
                        null
                )
        );

        verifyNoInteractions(
                resolver,
                generacion,
                auditoria
        );
    }

    @Test
    void noAuditarSiRegistroPersonasNoDisponible() {

        simularRol("COLECTOR");
        simularEstudiante();

        when(generacion.generarMensualidad(
                carnet,
                periodo,
                vencimiento
        )).thenThrow(
                new ResourceAccessException(
                        "Registro de Personas no disponible"
                )
        );

        assertThrows(
                ResourceAccessException.class,
                () -> servicio.generarMensualidad(
                        carnet,
                        periodo,
                        vencimiento,
                        null
                )
        );

        verifyNoInteractions(auditoria);
    }

    @Test
    void rechazarVencimientoPasado() {

        simularRol("COLECTOR");

        assertThrows(
                CobroException.class,
                () -> servicio.generarMensualidad(
                        carnet,
                        periodo,
                        LocalDate.now(zona).minusDays(1),
                        null
                )
        );

        verifyNoInteractions(
                resolver,
                generacion,
                auditoria
        );
    }
}