package com.colecturia.backend.service;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.entity.*;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.notificaciones.NotificacionCobroService;
import com.colecturia.backend.repository.*;
import org.springframework.security.oauth2.jwt.Jwt;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CobroServiceTests {
    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @Mock private PersonaRepository personas;
    @Mock private ObligacionRepository obligaciones;
    @Mock private TurnoCajaRepository turnos;
    @Mock private CobroRepository cobros;
    @Mock private DetalleCobroRepository detalles;
    @Mock private AccesoCajaService acceso;
    @Mock private IdempotenciaCobroService idempotencia;
    @Mock private AuditoriaCajaService auditoria;
    @Mock private NotificacionCobroService notificaciones;
    private final UUID actor = UUID.randomUUID();
    private final UUID clave = UUID.randomUUID();
    private final Jwt token = Jwt.withTokenValue("prueba").header("alg", "RS256").subject(actor.toString()).build();

    private CobroService service;
    private CobroRequest request;
    private Persona persona;
    private TurnoCaja turno;
    private Obligacion primera;
    private Obligacion segunda;

    @BeforeAll
    static void prepareValidation() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidation() {
        validatorFactory.close();
    }

    @BeforeEach
    void prepare() {
        service = new CobroService(personas, obligaciones, turnos, cobros, detalles, validator, acceso, idempotencia, auditoria, notificaciones);
        lenient().when(acceso.exigirColector(token)).thenReturn(actor);
        persona = new Persona();
        persona.setId(UUID.randomUUID());
        persona.setCarnet("PRUEBA-001");
        persona.setNombre("Persona de prueba");
        turno = new TurnoCaja();
        turno.setId(UUID.randomUUID());
        primera = obligation("3.00", "Carne");
        segunda = obligation("10.50", "Matricula");
        request = new CobroRequest();
        request.setPersonaId(persona.getId());
        request.setTurnoCajaId(turno.getId());
        request.setMedioPago("EFECTIVO");
        request.setObligacionesIds(List.of(primera.getId(), segunda.getId()));
        request.setImporte(new BigDecimal("13.50"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"EFECTIVO", "CHEQUE", "TARJETA"})
    void validPaymentPersistsCalculatedTotalAndAllDetails(String method) {
        selectionAvailable();
        request.setMedioPago(method);
        request.setReferenciaPago("EFECTIVO".equals(method) ? null : "  REF-001  ");
        UUID cobroId = UUID.randomUUID();
        when(cobros.save(any(Cobro.class))).thenAnswer(invocation -> {
            Cobro cobro = invocation.getArgument(0);
            cobro.setId(cobroId);
            return cobro;
        });

        var response = service.registrarCobro(request, clave, token).comprobante();

        ArgumentCaptor<Cobro> saved = ArgumentCaptor.forClass(Cobro.class);
        verify(cobros).save(saved.capture());
        assertThat(saved.getValue().getTotal()).isEqualByComparingTo("13.50");
        assertThat(saved.getValue().getPersona()).isSameAs(persona);
        assertThat(saved.getValue().getTurnoCaja()).isSameAs(turno);
        assertThat(saved.getValue().getMedioPago()).isEqualTo(method);
        assertThat(saved.getValue().getReferenciaPago()).isEqualTo("EFECTIVO".equals(method) ? null : "REF-001");
        assertThat(response.getCobroId()).isEqualTo(cobroId);
        assertThat(response.getCodigoQr()).isNotNull();
        assertThat(response.getTotal()).isEqualByComparingTo("13.50");
        assertThat(response.getDetalles()).hasSize(2);
        assertThat(primera.getEstado()).isEqualTo("PAGADA");
        assertThat(segunda.getEstado()).isEqualTo("PAGADA");
        verify(obligaciones).save(primera);
        verify(obligaciones).save(segunda);
        ArgumentCaptor<DetalleCobro> detail = ArgumentCaptor.forClass(DetalleCobro.class);
        verify(detalles, times(2)).save(detail.capture());
        assertThat(detail.getAllValues()).allSatisfy(value -> {
            assertThat(value.getCobro()).isSameAs(saved.getValue());
            assertThat(value.getVigente()).isTrue();
            assertThat(value.getMonto()).isEqualByComparingTo(value.getObligacion().getMonto());
        });
    }

    @Test
    void comparesAmountsByNumericValueRatherThanScale() {
        selectionAvailable();
        request.setImporte(new BigDecimal("13.5"));
        when(cobros.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        assertThat(service.registrarCobro(request, clave, token).comprobante().getTotal()).isEqualByComparingTo("13.50");
    }

    @ParameterizedTest
    @ValueSource(strings = {"13.49", "13.51", "1.00"})
    void rejectsUnderpaymentAndOverpaymentBeforeWriting(String amount) {
        selectionAvailable();
        request.setImporte(new BigDecimal(amount));
        CobroException failure = assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token));
        assertThat(failure.getStatus().value()).isEqualTo(400);
        assertThat(failure.getDetails()).containsKey("importe");
        noWrites();
        assertThat(primera.getEstado()).isEqualTo("PENDIENTE");
        assertThat(segunda.getEstado()).isEqualTo("PENDIENTE");
    }

    @Test
    void rejectsNullRequestBeforeAccessingRepositories() {
        assertThrows(CobroException.class, () -> service.registrarCobro(null, clave, token));
        verifyNoInteractions(personas, obligaciones, turnos, cobros, detalles);
    }

    @Test
    void requiresAmountEvenWhenServiceIsCalledDirectly() {
        request.setImporte(null);
        assertThrows(ConstraintViolationException.class, () -> service.registrarCobro(request, clave, token));
        verifyNoInteractions(personas, obligaciones, turnos, cobros, detalles);
    }

    @Test
    void rejectsRepeatedObligationsBeforeAccessingRepositories() {
        request.setObligacionesIds(List.of(primera.getId(), primera.getId()));
        CobroException failure = assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token));
        assertThat(failure.getDetails()).containsKey("obligacionesIds");
        verifyNoInteractions(personas, obligaciones, turnos, cobros, detalles);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CHEQUE", "TARJETA"})
    void requiresReferenceForNonCashPayments(String method) {
        request.setMedioPago(method);
        for (String reference : new String[] {null, "", "   "}) {
            request.setReferenciaPago(reference);
            CobroException failure = assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token));
            assertThat(failure.getDetails()).containsKey("referenciaPago");
        }
        verifyNoInteractions(personas, obligaciones, turnos, cobros, detalles);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CERRADO", ""})
    @NullSource
    void rejectsTurnThatIsNotOpen(String state) {
        turno.setEstado(state);
        when(turnos.findByIdForUpdate(turno.getId())).thenReturn(Optional.of(turno));
        CobroException failure = assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token));
        assertThat(failure.getStatus().value()).isEqualTo(409);
        noWrites();
    }

    @Test
    void rejectsTurnWithClosingTimeEvenIfStateSaysOpen() {
        turno.setCerradoEn(LocalDateTime.now());
        when(turnos.findByIdForUpdate(turno.getId())).thenReturn(Optional.of(turno));
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(409);
        noWrites();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false})
    @NullSource
    void rejectsInactiveOrUndefinedPerson(Boolean active) {
        turnoAndPersonAvailable();
        persona.setActivo(active);
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(422);
        noWrites();
    }

    @Test
    void missingTurnIs404() {
        when(turnos.findByIdForUpdate(turno.getId())).thenReturn(Optional.empty());
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(404);
        noWrites();
    }

    @Test
    void missingPersonIs404() {
        when(turnos.findByIdForUpdate(turno.getId())).thenReturn(Optional.of(turno));
        when(personas.findById(persona.getId())).thenReturn(Optional.empty());
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(404);
        noWrites();
    }

    @Test
    void missingObligationIs404() {
        turnoAndPersonAvailable();
        when(obligaciones.findAllForUpdate(request.getObligacionesIds())).thenReturn(List.of(primera));
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(404);
        noWrites();
    }

    @Test
    void cannotPayAnotherPersonsObligation() {
        selectionAvailable();
        Persona other = new Persona();
        other.setId(UUID.randomUUID());
        segunda.setPersona(other);
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(422);
        noWrites();
        assertThat(primera.getEstado()).isEqualTo("PENDIENTE");
    }

    @Test
    void obligationWithoutPersonIsRejected() {
        selectionAvailable();
        segunda.setPersona(null);
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(422);
        noWrites();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PAGADA", "ANULADA"})
    void rejectsNonPendingObligationWithoutChangingEarlierOnes(String state) {
        selectionAvailable();
        segunda.setEstado(state);
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(409);
        noWrites();
        assertThat(primera.getEstado()).isEqualTo("PENDIENTE");
        assertThat(segunda.getEstado()).isEqualTo(state);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "0.001"})
    @NullSource
    void rejectsInvalidStoredAmounts(String amount) {
        selectionAvailable();
        segunda.setMonto(amount == null ? null : new BigDecimal(amount));
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(422);
        noWrites();
    }

    @Test
    void missingReceiptIs404() {
        UUID id = UUID.randomUUID();
        when(cobros.findById(id)).thenReturn(Optional.empty());
        assertThat(assertThrows(CobroException.class, () -> service.consultarComprobante(id))
                .getStatus().value()).isEqualTo(404);
    }

    private Obligacion obligation(String amount, String name) {
        Arancel arancel = new Arancel();
        arancel.setNombre(name);
        Obligacion value = new Obligacion();
        value.setId(UUID.randomUUID());
        value.setPersona(persona);
        value.setArancel(arancel);
        value.setMonto(new BigDecimal(amount));
        return value;
    }

    private void turnoAndPersonAvailable() {
        when(turnos.findByIdForUpdate(turno.getId())).thenReturn(Optional.of(turno));
        when(personas.findById(persona.getId())).thenReturn(Optional.of(persona));
    }

    private void selectionAvailable() {
        turnoAndPersonAvailable();
        when(obligaciones.findAllForUpdate(request.getObligacionesIds())).thenReturn(List.of(primera, segunda));
    }

    private void noWrites() {
        verify(cobros, never()).save(any());
        verify(detalles, never()).save(any());
        verify(obligaciones, never()).save(any());
    }
}
