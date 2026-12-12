package com.colecturia.backend.integraciones.solvencia;

import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.integraciones.seguridad.SeguridadIntegracionesConfig;
import com.colecturia.backend.integraciones.solvencia.SolvenciaIntegracionResponse.RubroSolvenciaDto;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@TestPropertySource(properties = {
        "integraciones.biblioteca.api-key=test-bib-key",
        "integraciones.registro-personas.api-key=test-rp-key"
})
class SolvenciaIntegracionControllerTests {
    @Autowired
    private WebApplicationContext context;
    @Autowired
    private SolvenciaIntegracionService service;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(service);
        mvc = webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void rechazaSolicitudesSinApiKeyOConClaveInvalida() throws Exception {
        mvc.perform(get("/api/v1/integraciones/solvencia/MP22009"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error_code").value("ERR_AUTENTICACION_REQUERIDA"));

        mvc.perform(get("/api/v1/integraciones/solvencia/MP22009")
                        .header("X-API-Key", "clave-incorrecta"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error_code").value("ERR_AUTENTICACION_REQUERIDA"));

        verifyNoInteractions(service);
    }

    @Test
    void ambasClavesPuedenConsultarSolvenciaCompartida() throws Exception {
        when(service.consultarSolvencia(eq("MP22009"), eq(null)))
                .thenReturn(new SolvenciaIntegracionResponse(true, new BigDecimal("0.00"), List.of()));

        mvc.perform(get("/api/v1/integraciones/solvencia/MP22009")
                        .header("X-API-Key", "test-bib-key"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.solvente").value(true))
                .andExpect(jsonPath("$.totalDeuda").value(0.0))
                .andExpect(jsonPath("$.rubros").isEmpty());

        when(service.consultarSolvencia(eq("MP22009"), eq(List.of("MATRICULA", "MENSUALIDAD", "MULTA_BIBLIOTECA"))))
                .thenReturn(new SolvenciaIntegracionResponse(false, new BigDecimal("10.00"),
                        List.of(new RubroSolvenciaDto("MATRICULA", new BigDecimal("10.00"), "PENDIENTE"))));

        mvc.perform(get("/api/v1/integraciones/solvencia/MP22009")
                        .param("concepto", "MATRICULA,MENSUALIDAD,MULTA_BIBLIOTECA")
                        .header("X-API-Key", "test-rp-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solvente").value(false))
                .andExpect(jsonPath("$.totalDeuda").value(10.0))
                .andExpect(jsonPath("$.rubros[0].concepto").value("MATRICULA"))
                .andExpect(jsonPath("$.rubros[0].monto").value(10.0))
                .andExpect(jsonPath("$.rubros[0].estado").value("PENDIENTE"));
    }

    @Test
    void erroresDeNegocioYBaseDeDatosDevuelvenCodigosAdecuados() throws Exception {
        when(service.consultarSolvencia(eq("NO-EXISTE"), eq(null)))
                .thenThrow(CobroException.notFound("Persona no encontrada."));
        mvc.perform(get("/api/v1/integraciones/solvencia/NO-EXISTE")
                        .header("X-API-Key", "test-bib-key"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error_code").value("ERR_RECURSO_NO_ENCONTRADO"));

        when(service.consultarSolvencia(eq("MP22009"), eq(List.of("INVALIDO"))))
                .thenThrow(CobroException.invalid("concepto", "Concepto desconocido"));
        mvc.perform(get("/api/v1/integraciones/solvencia/MP22009")
                        .param("concepto", "INVALIDO")
                        .header("X-API-Key", "test-rp-key"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("ERR_REGLA_CAPTURA"));

        when(service.consultarSolvencia(eq("MP22009"), eq(null)))
                .thenThrow(new DataAccessResourceFailureException("Fallo BD"));
        mvc.perform(get("/api/v1/integraciones/solvencia/MP22009")
                        .header("X-API-Key", "test-bib-key"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error_code").value("ERR_BD_NO_DISPONIBLE"));
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import(SeguridadIntegracionesConfig.class)
    static class Config {
        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }

        @Bean
        SolvenciaIntegracionService service() {
            return mock(SolvenciaIntegracionService.class);
        }

        @Bean
        SolvenciaIntegracionController controller(SolvenciaIntegracionService service) {
            return new SolvenciaIntegracionController(service);
        }

        @Bean
        IntegracionesExceptionHandler exceptionHandler() {
            return new IntegracionesExceptionHandler();
        }
    }
}
