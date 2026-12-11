package com.colecturia.backend.integraciones.biblioteca;

import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.integraciones.biblioteca.MultaService.ResultadoRegistroMulta;
import com.colecturia.backend.integraciones.seguridad.SeguridadIntegracionesConfig;
import com.colecturia.backend.integraciones.solvencia.IntegracionesExceptionHandler;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class BibliotecaControllerTests {
    @Autowired
    private WebApplicationContext context;
    @Autowired
    private MultaService service;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reset(service);
        mvc = webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void rechazaSinApiKeyYSoloPermiteABiblioteca() throws Exception {
        String cuerpo = """
                {
                  "identificador": "MP22009",
                  "calidad": "ESTUDIANTE",
                  "dias_retraso": 3,
                  "referencia_prestamo": "LOAN-001"
                }
                """;

        mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("Idempotency-Key", "k-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error_code").value("ERR_AUTENTICACION_REQUERIDA"));

        mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("X-API-Key", "test-rp-key")
                        .header("Idempotency-Key", "k-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error_code").value("ERR_ACCESO_DENEGADO"));

        verifyNoInteractions(service);
    }

    @Test
    void registraMultaYReintentoIdempotenteConFormatoSnakeCase() throws Exception {
        UUID fineId = UUID.fromString("55555555-5555-4555-8555-555555555555");
        String cuerpo = """
                {
                  "identificador": "MP22009",
                  "calidad": "ESTUDIANTE",
                  "dias_retraso": 3,
                  "referencia_prestamo": "LOAN-001"
                }
                """;

        when(service.registrarMulta(any(), eq("k-1")))
                .thenReturn(new ResultadoRegistroMulta(
                        new RegistroMultaResponse(fineId, new BigDecimal("7.50"), "PENDIENTE"), false))
                .thenReturn(new ResultadoRegistroMulta(
                        new RegistroMultaResponse(fineId, new BigDecimal("7.50"), "PENDIENTE"), true));

        mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("X-API-Key", "test-bib-key")
                        .header("Idempotency-Key", "k-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotency-Replayed", "false"))
                .andExpect(jsonPath("$.fine_id").value(fineId.toString()))
                .andExpect(jsonPath("$.monto").value(7.5))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"));

        mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("X-API-Key", "test-bib-key")
                        .header("Idempotency-Key", "k-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(jsonPath("$.fine_id").value(fineId.toString()));
    }

    @Test
    void validaCamposYDevuelve409EnConflicto() throws Exception {
        String cuerpoInvalido = """
                {
                  "identificador": "MP22009",
                  "calidad": "ESTUDIANTE",
                  "dias_retraso": 0,
                  "referencia_prestamo": ""
                }
                """;
        mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("X-API-Key", "test-bib-key")
                        .header("Idempotency-Key", "k-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("ERR_SOLICITUD_INVALIDA"));

        when(service.registrarMulta(any(), eq("k-dup")))
                .thenThrow(CobroException.conflict("Ya existe una multa para esa referencia."));

        String cuerpoValido = """
                {
                  "identificador": "MP22009",
                  "calidad": "ESTUDIANTE",
                  "dias_retraso": 3,
                  "referencia_prestamo": "LOAN-001"
                }
                """;
        mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("X-API-Key", "test-bib-key")
                        .header("Idempotency-Key", "k-dup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoValido))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error_code").value("ERR_CONFLICTO_ESTADO"));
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
        MultaService service() {
            return mock(MultaService.class);
        }

        @Bean
        BibliotecaController controller(MultaService service) {
            return new BibliotecaController(service);
        }

        @Bean
        IntegracionesExceptionHandler exceptionHandler() {
            return new IntegracionesExceptionHandler();
        }
    }
}
