package com.colecturia.backend.controller;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.dto.RegistroCobroResult;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.exception.CobroExceptionHandler;
import com.colecturia.backend.exception.GlobalExceptionHandler;
import com.colecturia.backend.service.CobroService;
import com.colecturia.backend.service.ComprobanteService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

/** Pruebas MVC de negocio sin filtros de login ni acceso a PostgreSQL. */
class CobroControllerTests {
    private static ValidatorFactory validatorFactory;
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private CobroService service;
    private ComprobanteService comprobantes;
    private MockMvc mvc;

    @BeforeAll
    static void prepareValidation() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidation() {
        validatorFactory.close();
    }

    @BeforeEach
    void prepare() {
        service = mock(CobroService.class);
        comprobantes = mock(ComprobanteService.class);
        mvc = standaloneSetup(new CobroController(service, comprobantes), new OtherController())
                .setControllerAdvice(new CobroExceptionHandler(), new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .defaultRequest(get("/").header("Idempotency-Key", UUID.randomUUID().toString()))
                .setValidator(new SpringValidatorAdapter(validatorFactory.getValidator()))
                .build();
    }

    @Test
    void createdPaymentReturns201AndLocation() throws Exception {
        UUID id = UUID.randomUUID();
        ComprobanteResponse response = new ComprobanteResponse();
        response.setCobroId(id);
        response.setTotal(new BigDecimal("13.50"));
        when(service.registrarCobro(any(), any(), any())).thenReturn(new RegistroCobroResult(response, false));

        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(validRequest())))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/cobros/" + id))
                .andExpect(jsonPath("$.cobroId").value(id.toString()))
                .andExpect(jsonPath("$.total").value(13.50));
    }

    @Test
    void replayReturns200WithOriginalLocationAndReplayHeader() throws Exception {
        ComprobanteResponse response = new ComprobanteResponse();
        response.setCobroId(UUID.randomUUID());
        when(service.registrarCobro(any(), any(), any())).thenReturn(new RegistroCobroResult(response, true));
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(validRequest())))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/v1/cobros/" + response.getCobroId()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "no-es-uuid", "1-1-1-1-1"})
    void malformedIdempotencyKeyIs400(String key) throws Exception {
        mvc.perform(post("/api/v1/cobros").header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).content(body(validRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details['Idempotency-Key']").exists());
        verifyNoInteractions(service);
    }

    @Test
    void idempotencyHeaderIsRequiredEvenWithValidBody() throws Exception {
        MockMvc withoutDefaultHeader = standaloneSetup(new CobroController(service, comprobantes))
                .setControllerAdvice(new CobroExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
        withoutDefaultHeader.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON)
                .content(body(validRequest())))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void missingFieldsReturn400WithFieldDetailsWithoutCallingService() throws Exception {
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("ERR_SOLICITUD_INVALIDA"))
                .andExpect(jsonPath("$.details.personaId").exists())
                .andExpect(jsonPath("$.details.turnoCajaId").exists())
                .andExpect(jsonPath("$.details.obligacionesIds").exists())
                .andExpect(jsonPath("$.details.importe").exists());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "0.001", "13.501", "100000000.00"})
    void invalidAmountsNeverReachTheService(String amount) throws Exception {
        CobroRequest request = validRequest();
        request.setImporte(new BigDecimal(amount));
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.importe").exists());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"OTRO", "efectivo", "", "   "})
    void rejectsUnknownOrEmptyPaymentMethods(String method) throws Exception {
        CobroRequest request = validRequest();
        request.setMedioPago(method);
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.medioPago").exists());
        verifyNoInteractions(service);
    }

    @Test
    void emptyObligationsAreRejected() throws Exception {
        CobroRequest request = validRequest();
        request.setObligacionesIds(List.of());
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.obligacionesIds").exists());
        verifyNoInteractions(service);
    }

    @Test
    void nullObligationIdsAreRejected() throws Exception {
        CobroRequest request = validRequest();
        request.setObligacionesIds(Arrays.asList(UUID.randomUUID(), null));
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("ERR_SOLICITUD_INVALIDA"));
        verifyNoInteractions(service);
    }

    @Test
    void referenceMustFitTheExistingDatabaseColumn() throws Exception {
        CobroRequest request = validRequest();
        request.setReferenciaPago("X".repeat(201));
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.referenciaPago").exists());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "[]", "null", "{\"personaId\":\"no-es-uuid\"}", "{\"importe\":\"abc\"}"})
    void malformedBodiesReturn400WithoutExposingParsingInternals(String json) throws Exception {
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("ERR_SOLICITUD_INVALIDA"))
                .andExpect(jsonPath("$.path").value("/api/v1/cobros"))
                .andExpect(jsonPath("$.stackTrace").doesNotExist());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @MethodSource("businessErrors")
    void returnsSpecificStatusesForBusinessFailures(CobroException failure) throws Exception {
        when(service.registrarCobro(any(), any(), any())).thenThrow(failure);
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(validRequest())))
                .andExpect(status().is(failure.getStatus().value()))
                .andExpect(jsonPath("$.error_code").value(failure.getCode()))
                .andExpect(jsonPath("$.message").value(failure.getMessage()))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    static Stream<CobroException> businessErrors() {
        return Stream.of(CobroException.invalid("importe", "Importe incorrecto"),
                CobroException.notFound("Persona no encontrada"),
                CobroException.conflict("Turno cerrado"),
                CobroException.invalidEntity("Persona inactiva"));
    }

    @Test
    void databaseOutageReturns503WithoutConnectionDetails() throws Exception {
        when(service.registrarCobro(any(), any(), any())).thenThrow(new DataAccessResourceFailureException("servidor interno privado"));
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(validRequest())))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error_code").value("ERR_BD_NO_DISPONIBLE"))
                .andExpect(content().string(not(containsString("servidor interno privado"))));
    }

    @Test
    void unexpectedErrorsReturn500WithoutLeakingInternalMessages() throws Exception {
        when(service.registrarCobro(any(), any(), any())).thenThrow(new IllegalStateException("consulta SQL privada de prueba"));
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.APPLICATION_JSON).content(body(validRequest())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error_code").value("ERR_INTERNO"))
                .andExpect(content().string(not(containsString("consulta SQL privada"))));
    }

    @Test
    void malformedReceiptIdIs400() throws Exception {
        mvc.perform(get("/api/v1/cobros/no-es-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("ERR_SOLICITUD_INVALIDA"));
        verifyNoInteractions(service);
    }

    @Test
    void missingReceiptIs404() throws Exception {
        UUID id = UUID.randomUUID();
        when(comprobantes.consultar(org.mockito.ArgumentMatchers.eq(id), any())).thenThrow(CobroException.notFound("Comprobante no encontrado"));
        mvc.perform(get("/api/v1/cobros/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error_code").value("ERR_RECURSO_NO_ENCONTRADO"));
    }

    @Test
    void unsupportedContentTypeRetains415() throws Exception {
        mvc.perform(post("/api/v1/cobros").contentType(MediaType.TEXT_PLAIN).content(body(validRequest())))
                .andExpect(status().isUnsupportedMediaType());
        verifyNoInteractions(service);
    }

    @Test
    void otherControllersKeepTheirOriginalErrorHandling() throws Exception {
        mvc.perform(get("/prueba-ajena"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Respuesta original"))
                .andExpect(jsonPath("$.error_code").doesNotExist());
    }

    private CobroRequest validRequest() {
        CobroRequest request = new CobroRequest();
        request.setPersonaId(UUID.randomUUID());
        request.setTurnoCajaId(UUID.randomUUID());
        request.setMedioPago("EFECTIVO");
        request.setObligacionesIds(List.of(UUID.randomUUID()));
        request.setImporte(new BigDecimal("13.50"));
        return request;
    }

    private String body(CobroRequest request) {
        return JSON.writeValueAsString(request);
    }

    @RestController
    static class OtherController {
        @GetMapping("/prueba-ajena")
        public String originalBehavior() {
            throw new RuntimeException("Respuesta original");
        }
    }
}
