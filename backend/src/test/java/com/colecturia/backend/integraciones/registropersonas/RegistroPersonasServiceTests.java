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

    private PersonaExternaDto crearPersona(
            String identificador,
            String estado,
            String calidad,
            BigDecimal cuota) {

        return new PersonaExternaDto(
                identificador,
                estado,
                cuota,
                calidad,
                new BigDecimal("8.5")
        );
    }

    @Test
    void consultarPersonaActiva() {

        PersonaExternaDto persona = crearPersona(
                "ST24001",
                "ACTIVO",
                "ESTUDIANTE",
                new BigDecimal("25.00")
        );

        when(cliente.consultarPersona("ST24001"))
                .thenReturn(persona);

        assertEquals(
                persona,
                servicio.consultarPersona("ST24001")
        );
    }

    @Test
    void consultarMensualidadCorrecta() {

        when(cliente.consultarPersona("ST24001"))
                .thenReturn(crearPersona(
                        "ST24001",
                        "ACTIVO",
                        "ESTUDIANTE",
                        new BigDecimal("25.00")
                ));

        assertEquals(
                new BigDecimal("25.00"),
                servicio.consultarMensualidad("ST24001")
        );
    }

    @Test
    void rechazarPersonaInactiva() {

        when(cliente.consultarPersona("ST24001"))
                .thenReturn(crearPersona(
                        "ST24001",
                        "INACTIVO",
                        "ESTUDIANTE",
                        new BigDecimal("25.00")
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarPersona("ST24001")
        );
    }

    @Test
    void rechazarMensualidadDeDocente() {

        when(cliente.consultarPersona("DO24001"))
                .thenReturn(crearPersona(
                        "DO24001",
                        "ACTIVO",
                        "DOCENTE",
                        null
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarMensualidad("DO24001")
        );
    }

    @Test
    void rechazarMensualidadNegativa() {

        when(cliente.consultarPersona("ST24001"))
                .thenReturn(crearPersona(
                        "ST24001",
                        "ACTIVO",
                        "ESTUDIANTE",
                        new BigDecimal("-5.00")
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarMensualidad("ST24001")
        );
    }

    @Test
    void rechazarIdentificadorDistinto() {

        when(cliente.consultarPersona("ST24001"))
                .thenReturn(crearPersona(
                        "ST24002",
                        "ACTIVO",
                        "ESTUDIANTE",
                        new BigDecimal("25.00")
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarPersona("ST24001")
        );
    }

    @Test
    void aceptarMensualidadCero() {

        when(cliente.consultarPersona("ST00003"))
                .thenReturn(crearPersona(
                        "ST00003",
                        "ACTIVO",
                        "ESTUDIANTE",
                        BigDecimal.ZERO
                ));

        assertEquals(
                BigDecimal.ZERO,
                servicio.consultarMensualidad("ST00003")
        );
    }

    @Test
    void rechazarMensualidadNula() {

        when(cliente.consultarPersona("ST24001"))
                .thenReturn(crearPersona(
                        "ST24001",
                        "ACTIVO",
                        "ESTUDIANTE",
                        null
                ));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarMensualidad("ST24001")
        );
    }

    @Test
    void rechazarIdentificadorVacio() {

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.consultarPersona(" ")
        );

        verifyNoInteractions(cliente);
    }

    @Test
    void rechazarRespuestaVacia() {

        when(cliente.consultarPersona("ST24001"))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> servicio.consultarPersona("ST24001")
        );
    }
}