package com.colecturia.backend.controller;

import com.colecturia.backend.dto.TurnoCajaResponse;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.exception.CobroExceptionHandler;
import com.colecturia.backend.service.TurnoCajaService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class TurnoCajaControllerTests {
    private static ValidatorFactory validation;
    private TurnoCajaService service;
    private MockMvc mvc;

    @BeforeAll static void validator() { validation = Validation.buildDefaultValidatorFactory(); }
    @AfterAll static void close() { validation.close(); }

    @BeforeEach void prepare() {
        service = mock(TurnoCajaService.class);
        mvc = standaloneSetup(new TurnoCajaController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new CobroExceptionHandler())
                .setValidator(new SpringValidatorAdapter(validation.getValidator())).build();
    }

    @Test void openingReturns201AndLocation() throws Exception {
        UUID id = UUID.randomUUID();
        when(service.abrir(any(), any())).thenReturn(response(id));
        mvc.perform(post("/api/v1/turnos-caja").contentType(MediaType.APPLICATION_JSON).content("{\"caja\":\"CAJA-01\"}"))
                .andExpect(status().isCreated()).andExpect(header().string("Location", "/api/v1/turnos-caja/"+id))
                .andExpect(jsonPath("$.turnoCajaId").value(id.toString()));
    }

    @ParameterizedTest @ValueSource(strings = {"{}", "{\"caja\":\"   \"}", "{\"caja\":\"123456789012345678901\"}"})
    void invalidBoxNeverReachesService(String body) throws Exception {
        mvc.perform(post("/api/v1/turnos-caja").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.caja").exists());
        verifyNoInteractions(service);
    }

    @ParameterizedTest @ValueSource(strings = {"{}", "{\"efectivoContado\":-1}", "{\"efectivoContado\":1.001}"})
    void invalidCashCountNeverReachesService(String body) throws Exception {
        mvc.perform(post("/api/v1/turnos-caja/"+UUID.randomUUID()+"/cierre").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.efectivoContado").exists());
        verifyNoInteractions(service);
    }

    @Test void currentTurnAndClosureUseSameBusinessErrorFormat() throws Exception {
        when(service.consultarActual(eq("CAJA-01"), any())).thenThrow(CobroException.forbidden("Turno de otro usuario"));
        mvc.perform(get("/api/v1/turnos-caja/actual").param("caja","CAJA-01"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error_code").value("ERR_ACCESO_DENEGADO"));
        when(service.cerrar(any(), any(), any())).thenThrow(CobroException.invalid("observacion","Explica la diferencia"));
        mvc.perform(post("/api/v1/turnos-caja/"+UUID.randomUUID()+"/cierre").contentType(MediaType.APPLICATION_JSON).content("{\"efectivoContado\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.observacion").exists());
    }

    @Test void databaseRaceReturns409WithoutSqlDetails() throws Exception {
        when(service.abrir(any(), any())).thenThrow(new org.springframework.dao.DataIntegrityViolationException("SQL privado"));
        mvc.perform(post("/api/v1/turnos-caja").contentType(MediaType.APPLICATION_JSON).content("{\"caja\":\"CAJA-01\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error_code").value("ERR_CONFLICTO_ESTADO"));
    }

    private TurnoCajaResponse response(UUID id) {
        return new TurnoCajaResponse(id,"CAJA-01",LocalDate.now(),"ABIERTO",UUID.randomUUID(),null,
                BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,null,null,null);
    }
}
