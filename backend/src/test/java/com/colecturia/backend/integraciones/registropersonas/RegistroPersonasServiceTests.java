package com.colecturia.backend.integraciones.registropersonas;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegistroPersonasServiceTests {

    private RegistroPersonasClient cliente;
    private RegistroPersonasService servicio;

    @BeforeEach
    void preparar() {
        cliente = mock(RegistroPersonasClient.class);
        servicio = new RegistroPersonasService(cliente);
    }

    @Test
    void consultarPersonaActiva() {

        PersonaExternaDto persona = new PersonaExternaDto(
                "EST-001",
                "PRUEBA001",
                "Estudiante de prueba",
                "ESTUDIANTE",
                true,
                new BigDecimal("25.00")
        );

        when(cliente.consultarPersona("EST-001"))
                .thenReturn(persona);

        assertEquals(
                persona,
                servicio.consultarPersona("EST-001")
        );
    }

    @Test
    void consultarMensualidadCorrecta() {

        when(cliente.consultarPersona("EST-001"))
                .thenReturn(new PersonaExternaDto(
                        "EST-001",
                        "PRUEBA001",
                        "Estudiante de prueba",
                        "ESTUDIANTE",
                        true,
                        new BigDecimal("25.00")
                ));

        assertEquals(
                new BigDecimal("25.00"),
                servicio.consultarMensualidad("EST-001")
        );
    }

    @Test
    void rechazarPersonaInactiva() {

        when(cliente.consultarPersona("EST-001"))
                .thenReturn(new PersonaExternaDto(
                        "EST-001",
                        "PRUEBA001",
                        "Estudiante inactivo",
                        "ESTUDIANTE",
                        false,
                        new BigDecimal("25.00")
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarPersona("EST-001")
        );
    }

    @Test
    void rechazarMensualidadDeDocente() {

        when(cliente.consultarPersona("DOC-001"))
                .thenReturn(new PersonaExternaDto(
                        "DOC-001",
                        "PRUEBA002",
                        "Docente de prueba",
                        "DOCENTE",
                        true,
                        null
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarMensualidad("DOC-001")
        );
    }

    @Test
    void rechazarMensualidadNegativa() {

        when(cliente.consultarPersona("EST-001"))
                .thenReturn(new PersonaExternaDto(
                        "EST-001",
                        "PRUEBA001",
                        "Estudiante de prueba",
                        "ESTUDIANTE",
                        true,
                        new BigDecimal("-5.00")
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarMensualidad("EST-001")
        );
    }

    @Test
    void rechazarIdentificadorDistinto() {

        when(cliente.consultarPersona("EST-001"))
                .thenReturn(new PersonaExternaDto(
                        "EST-002",
                        "PRUEBA002",
                        "Otro estudiante",
                        "ESTUDIANTE",
                        true,
                        new BigDecimal("25.00")
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarPersona("EST-001")
        );
    }
}