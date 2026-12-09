package com.colecturia.backend.service;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.entity.Arancel;
import com.colecturia.backend.entity.Cobro;
import com.colecturia.backend.entity.DetalleCobro;
import com.colecturia.backend.entity.Obligacion;
import com.colecturia.backend.entity.Persona;
import com.colecturia.backend.entity.TurnoCaja;
import com.colecturia.backend.entity.Usuario;
import com.colecturia.backend.exception.CobroException;
import jakarta.persistence.EntityManager;
import org.springframework.security.oauth2.jwt.Jwt;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Requiere ejecucion explicita con test-postgres.ps1. Todos los registros se revierten. */
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_INTEGRATION", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.defer-datasource-initialization=false"
})
@ActiveProfiles("postgres-integration")
@Transactional
@Rollback
class CobroPostgresIT {
    @Autowired private CobroService service;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;

    private Persona persona;
    private TurnoCaja turno;
    private Obligacion primera;
    private Obligacion segunda;
    private CobroRequest request;
    private Jwt token;
    private UUID clave;

    @BeforeEach
    void prepareFixtures() {
        assertThat(jdbc.queryForObject("SELECT current_database()", String.class))
                .as("La prueba debe ejecutarse sobre colecturia_db")
                .isEqualTo("colecturia_db");
        assertThat(TestTransaction.isActive()).isTrue();
        assertThat(TestTransaction.isFlaggedForRollback()).isTrue();

        String marker = UUID.randomUUID().toString();
        persona = new Persona();
        persona.setCarnet("IT-" + marker.substring(0, 16));
        persona.setNombre("Persona sintetica de integracion");
        persona.setCalidad("ESTUDIANTE");
        entityManager.persist(persona);

        Usuario usuario = new Usuario();
        usuario.setUsername("it-" + marker);
        usuario.setEmail(marker + "@example.invalid");
        usuario.setPersonaId(persona.getId());
        entityManager.persist(usuario);
        entityManager.flush();
        jdbc.update("INSERT INTO rol (nombre) VALUES ('COLECTOR') ON CONFLICT (nombre) DO NOTHING");
        jdbc.update("INSERT INTO usuario_rol (usuario_id, rol_id) SELECT ?, id FROM rol WHERE nombre='COLECTOR'", usuario.getId());
        token = Jwt.withTokenValue("prueba").header("alg", "RS256").subject(usuario.getId().toString()).build();
        clave = UUID.randomUUID();

        turno = new TurnoCaja();
        turno.setCaja("IT-" + marker.substring(0, 16));
        turno.setFecha(LocalDate.now());
        turno.setAbiertoPor(usuario);
        entityManager.persist(turno);

        Arancel arancel = new Arancel();
        arancel.setNombre("Arancel sintetico de integracion");
        entityManager.persist(arancel);
        primera = obligation(arancel, "3.00");
        segunda = obligation(arancel, "10.50");
        entityManager.flush();

        request = new CobroRequest();
        request.setPersonaId(persona.getId());
        request.setTurnoCajaId(turno.getId());
        request.setObligacionesIds(List.of(primera.getId(), segunda.getId()));
        request.setMedioPago("EFECTIVO");
        request.setImporte(new BigDecimal("13.50"));
        // Obliga al servicio a recuperar los datos desde PostgreSQL.
        entityManager.clear();
    }

    @AfterEach
    void rollbackAndVerifyCleanup() {
        if (TestTransaction.isActive()) {
            TestTransaction.flagForRollback();
            TestTransaction.end();
        }
        if (persona != null && persona.getId() != null) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM public.persona WHERE id=?",
                    Long.class, persona.getId())).as("Los datos sinteticos deben haberse revertido").isZero();
        }
        if (turno != null && turno.getId() != null) {
            assertThat(paymentCount()).isZero();
        }
    }

    @Test
    void persistsPaymentDetailsAndPaidStatesInPostgres() {
        var response = service.registrarCobro(request, clave, token).comprobante();
        entityManager.flush();
        entityManager.clear();

        assertThat(paymentCount()).isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT total FROM public.cobro WHERE id=?",
                BigDecimal.class, response.getCobroId())).isEqualByComparingTo("13.50");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM public.detalle_cobro WHERE cobro_id=? AND vigente",
                Long.class, response.getCobroId())).isEqualTo(2L);
        assertThat(state(primera.getId())).isEqualTo("PAGADA");
        assertThat(state(segunda.getId())).isEqualTo("PAGADA");
        assertThat(service.consultarComprobante(response.getCobroId()).getDetalles()).hasSize(2);
    }

    @Test
    void invalidAmountLeavesNoPaymentAndKeepsObligationsPending() {
        request.setImporte(new BigDecimal("13.49"));
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(400);
        entityManager.flush();
        assertThat(paymentCount()).isZero();
        assertThat(state(primera.getId())).isEqualTo("PENDIENTE");
        assertThat(state(segunda.getId())).isEqualTo("PENDIENTE");
    }

    @Test
    void inactivePersonCannotCreatePayment() {
        jdbc.update("UPDATE public.persona SET activo=false WHERE id=?", persona.getId());
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(422);
        assertThat(paymentCount()).isZero();
    }

    @Test
    void paidObligationDoesNotChangeOtherObligations() {
        jdbc.update("UPDATE public.obligacion SET estado='PAGADA' WHERE id=?", segunda.getId());
        assertThat(assertThrows(CobroException.class, () -> service.registrarCobro(request, clave, token))
                .getStatus().value()).isEqualTo(409);
        assertThat(paymentCount()).isZero();
        assertThat(state(primera.getId())).isEqualTo("PENDIENTE");
    }

    @Test
    void databaseFailureAfterWritesIsRolledBackWithAllTestData() {
        // Simula que ya existe un detalle vigente para una obligacion.
        Cobro existing = new Cobro();
        existing.setPersona(entityManager.getReference(Persona.class, persona.getId()));
        existing.setTurnoCaja(entityManager.getReference(TurnoCaja.class, turno.getId()));
        existing.setMedioPago("EFECTIVO");
        existing.setTotal(new BigDecimal("10.50"));
        entityManager.persist(existing);
        DetalleCobro detail = new DetalleCobro();
        detail.setCobro(existing);
        detail.setObligacion(entityManager.getReference(Obligacion.class, segunda.getId()));
        detail.setMonto(new BigDecimal("10.50"));
        entityManager.persist(detail);
        entityManager.flush();
        entityManager.clear();

        Throwable failure = catchThrowable(() -> {
            service.registrarCobro(request, clave, token);
            entityManager.flush();
        });
        assertThat(failure).isNotNull().hasStackTraceContaining("uq_detalle_activo");

        TestTransaction.flagForRollback();
        TestTransaction.end();
        assertThat(paymentCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM public.detalle_cobro WHERE obligacion_id IN (?,?)",
                Long.class, primera.getId(), segunda.getId())).isZero();
    }

    private Obligacion obligation(Arancel arancel, String amount) {
        Obligacion obligation = new Obligacion();
        obligation.setPersona(persona);
        obligation.setArancel(arancel);
        obligation.setMonto(new BigDecimal(amount));
        entityManager.persist(obligation);
        return obligation;
    }

    private Long paymentCount() {
        return jdbc.queryForObject("SELECT count(*) FROM public.cobro WHERE turno_caja_id=?", Long.class, turno.getId());
    }

    private String state(UUID id) {
        return jdbc.queryForObject("SELECT estado FROM public.obligacion WHERE id=?", String.class, id);
    }
}
