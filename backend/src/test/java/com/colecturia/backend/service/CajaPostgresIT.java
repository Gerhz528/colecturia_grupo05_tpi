package com.colecturia.backend.service;

import com.colecturia.backend.dto.*;
import com.colecturia.backend.exception.CobroException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.*;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

/** Estas pruebas CONFIRMAN transacciones y requieren el cluster desechable del script. */
@EnabledIfEnvironmentVariable(named = "RUN_CAJA_POSTGRES_ISOLATED", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.sql.init.mode=never", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.defer-datasource-initialization=false", "spring.datasource.hikari.maximum-pool-size=6"
})
@ActiveProfiles("postgres-integration")
class CajaPostgresIT {
    @Autowired private CobroService cobros;
    @Autowired private TurnoCajaService turnos;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager manager;
    private UUID actor, otro, persona, arancel, primera, segunda, turnoId;
    private Jwt token, otroToken;
    private String caja;
    private boolean isolatedVerified;

    @BeforeEach
    void fixtures() {
        String expected = System.getenv("CAJA_ISOLATED_DATA_DIRECTORY");
        assertThat(expected).isNotBlank().contains("pg-bloque2-");
        assertThat(Path.of(jdbc.queryForObject("SHOW data_directory", String.class)).toAbsolutePath().normalize())
                .isEqualTo(Path.of(expected).toAbsolutePath().normalize());
        assertThat(jdbc.queryForObject("SELECT current_database()", String.class)).isEqualTo("colecturia_db");
        isolatedVerified = true;
        actor = UUID.randomUUID();
        otro = UUID.randomUUID();
        persona = UUID.randomUUID();
        arancel = UUID.randomUUID();
        primera = UUID.randomUUID();
        segunda = UUID.randomUUID();
        caja = "IT-" + actor.toString().substring(0, 16);
        jdbc.update("INSERT INTO persona (id,carnet,nombre,calidad) VALUES (?,?,?,?)",
                persona, caja, "Persona sintetica bloque 2", "ESTUDIANTE");
        for (UUID id : List.of(actor, otro)) {
            jdbc.update("INSERT INTO usuario (id,username,email) VALUES (?,?,?)", id, "it-"+id, id+"@example.invalid");
        }
        for (String rol : List.of("COLECTOR", "COLECTOR_GENERAL", "MIEMBRO")) {
            jdbc.update("INSERT INTO rol (nombre) VALUES (?) ON CONFLICT (nombre) DO NOTHING", rol);
        }
        rol(actor, "COLECTOR");
        rol(otro, "COLECTOR_GENERAL");
        token = token(actor);
        otroToken = token(otro);
        jdbc.update("INSERT INTO arancel (id,nombre) VALUES (?,?)", arancel, "Arancel sintetico bloque 2");
        obligacion(primera, "3.00");
        obligacion(segunda, "10.50");
        turnoId = turnos.abrir(new AperturaTurnoRequest(caja), token).turnoCajaId();
    }

    @AfterEach
    void cleanup() {
        if (!isolatedVerified || actor == null || otro == null) return;
        jdbc.update("DELETE FROM evento_auditoria WHERE usuario_id IN (?,?)", actor, otro);
        jdbc.update("DELETE FROM solicitud_cobro WHERE usuario_id IN (?,?)", actor, otro);
        jdbc.update("DELETE FROM notificacion WHERE persona_id=?", persona);
        jdbc.update("DELETE FROM detalle_cobro WHERE cobro_id IN (SELECT c.id FROM cobro c JOIN turno_caja t ON t.id=c.turno_caja_id WHERE t.abierto_por IN (?,?))", actor, otro);
        jdbc.update("DELETE FROM cobro WHERE turno_caja_id IN (SELECT id FROM turno_caja WHERE abierto_por IN (?,?))", actor, otro);
        jdbc.update("DELETE FROM obligacion WHERE persona_id=?", persona);
        jdbc.update("DELETE FROM turno_caja WHERE abierto_por IN (?,?)", actor, otro);
        jdbc.update("DELETE FROM usuario_rol WHERE usuario_id IN (?,?)", actor, otro);
        jdbc.update("DELETE FROM usuario WHERE id IN (?,?)", actor, otro);
        jdbc.update("DELETE FROM persona WHERE id=?", persona);
        jdbc.update("DELETE FROM arancel WHERE id=?", arancel);
        assertThat(count("SELECT count(*) FROM usuario WHERE id IN (?,?)", actor, otro)).isZero();
    }

    @Test
    void openingCurrentQueryAndOnlyOneTurnPerBoxAndDay() {
        assertThat(turnos.consultarActual(caja.toLowerCase(), token).turnoCajaId()).isEqualTo(turnoId);
        conflict(() -> turnos.abrir(new AperturaTurnoRequest(caja.toLowerCase() + " "), token), 409);
        assertThat(count("SELECT count(*) FROM evento_auditoria WHERE usuario_id=? AND accion='APERTURA_CAJA'", actor)).isEqualTo(1);
        turnos.cerrar(turnoId, new CierreTurnoRequest(BigDecimal.ZERO, null), token);
        conflict(() -> turnos.abrir(new AperturaTurnoRequest(caja), token), 409);
        conflict(() -> turnos.consultarActual(caja, token), 404);
    }

    @Test
    void actualRolesAndOwnershipAreEnforcedWithoutChangingLogin() {
        conflict(() -> cobros.registrarCobro(request(), UUID.randomUUID(), null), 401);
        rol(actor, "MIEMBRO");
        conflict(() -> turnos.consultar(turnoId, token), 403);
        conflict(() -> cobros.registrarCobro(request(), UUID.randomUUID(), token), 403);
        rol(actor, "COLECTOR");
        jdbc.update("UPDATE usuario SET activo=false WHERE id=?", actor);
        conflict(() -> turnos.cerrar(turnoId, new CierreTurnoRequest(BigDecimal.ZERO, null), token), 403);
        jdbc.update("UPDATE usuario SET activo=true WHERE id=?", actor);
        conflict(() -> turnos.consultar(turnoId, otroToken), 403);
        conflict(() -> turnos.cerrar(turnoId, new CierreTurnoRequest(BigDecimal.ZERO, null), otroToken), 403);
        conflict(() -> cobros.registrarCobro(request(), UUID.randomUUID(), otroToken), 403);
        assertThat(count("SELECT count(*) FROM solicitud_cobro WHERE usuario_id IN (?,?)", actor, otro)).isZero();
    }

    @Test
    void replaySurvivesClosingAndReturnsOriginalSnapshot() {
        CobroRequest request = request();
        UUID key = UUID.randomUUID();
        var first = cobros.registrarCobro(request, key, token);
        assertThat(first.repetido()).isFalse();
        turnos.cerrar(turnoId, new CierreTurnoRequest(new BigDecimal("13.50"), null), token);
        jdbc.update("UPDATE persona SET nombre='Nombre cambiado despues del cobro' WHERE id=?", persona);
        request.setObligacionesIds(List.of(segunda, primera));
        request.setImporte(new BigDecimal("13.5"));
        var replay = cobros.registrarCobro(request, key, token);
        assertThat(replay.repetido()).isTrue();
        assertThat(replay.comprobante()).usingRecursiveComparison().isEqualTo(first.comprobante());
        request.setImporte(new BigDecimal("13.51"));
        conflict(() -> cobros.registrarCobro(request, key, token), 409);
        assertThat(payments()).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM solicitud_cobro WHERE usuario_id=?", actor)).isEqualTo(1);
        assertThat(audits("REGISTRO_COBRO")).isEqualTo(1);
    }

    @Test
    void cashReconciliationSeparatesCashChequeAndCardAndRequiresObservationOnDifference() {
        CobroRequest cash = request();
        cash.setObligacionesIds(List.of(primera));
        cash.setImporte(new BigDecimal("3.00"));
        cobros.registrarCobro(cash, UUID.randomUUID(), token);
        CobroRequest cheque = request();
        cheque.setObligacionesIds(List.of(segunda));
        cheque.setImporte(new BigDecimal("10.50"));
        cheque.setMedioPago("CHEQUE");
        cheque.setReferenciaPago("CH-SINTETICO");
        cobros.registrarCobro(cheque, UUID.randomUUID(), token);
        UUID third = UUID.randomUUID();
        obligacion(third, "7.25");
        CobroRequest card = request();
        card.setObligacionesIds(List.of(third));
        card.setImporte(new BigDecimal("7.25"));
        card.setMedioPago("TARJETA");
        card.setReferenciaPago("TJ-SINTETICO");
        cobros.registrarCobro(card, UUID.randomUUID(), token);
        conflict(() -> turnos.cerrar(turnoId, new CierreTurnoRequest(new BigDecimal("2.50"), "  "), token), 400);
        assertThat(turnos.consultar(turnoId, token).estado()).isEqualTo("ABIERTO");
        assertThat(audits("CIERRE_CAJA")).isZero();
        var closed = turnos.cerrar(turnoId, new CierreTurnoRequest(new BigDecimal("2.50"), " Faltante de prueba "), token);
        assertThat(closed.totalEfectivo()).isEqualByComparingTo("3.00");
        assertThat(closed.totalCheque()).isEqualByComparingTo("10.50");
        assertThat(closed.totalTarjeta()).isEqualByComparingTo("7.25");
        assertThat(closed.totalCobrado()).isEqualByComparingTo("20.75");
        assertThat(closed.diferenciaEfectivo()).isEqualByComparingTo("-0.50");
        assertThat(closed.observacionCierre()).isEqualTo("Faltante de prueba");
        assertThat(closed.cerradoEn()).isNotNull();
        assertThat(turnos.consultar(turnoId, token)).isEqualTo(closed);
        conflict(() -> turnos.cerrar(turnoId, new CierreTurnoRequest(new BigDecimal("3.00"), null), token), 409);
        conflict(() -> cobros.registrarCobro(request(), UUID.randomUUID(), token), 409);
        assertThat(audits("CIERRE_CAJA")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM solicitud_cobro WHERE usuario_id=? AND cobro_id IS NULL", actor)).isZero();
    }

    @Test
    void simultaneousSameKeyWaitsAndReplaysOnlyOnePayment() throws Exception {
        UUID key = UUID.randomUUID();
        var results = holdTransactionAndContend(() -> cobros.registrarCobro(request(), key, token),
                () -> cobros.registrarCobro(request(), key, token));
        var first = (RegistroCobroResult) results.get(0);
        var replay = (RegistroCobroResult) results.get(1);
        assertThat(first.repetido()).isFalse();
        assertThat(replay.repetido()).isTrue();
        assertThat(first.comprobante()).usingRecursiveComparison().isEqualTo(replay.comprobante());
        assertThat(payments()).isEqualTo(1);
        assertThat(audits("REGISTRO_COBRO")).isEqualTo(1);
    }

    @Test
    void simultaneousDifferentKeysAndTurnsCannotPaySameObligations() throws Exception {
        UUID otherTurn = turnos.abrir(new AperturaTurnoRequest("OT-"+otro.toString().substring(0,16)), otroToken).turnoCajaId();
        CobroRequest competing = request();
        competing.setTurnoCajaId(otherTurn);
        var results = holdTransactionAndContend(() -> cobros.registrarCobro(request(), UUID.randomUUID(), token),
                () -> catchThrowable(() -> cobros.registrarCobro(competing, UUID.randomUUID(), otroToken)));
        assertThat(results.get(1)).isInstanceOfSatisfying(CobroException.class,
                e -> assertThat(e.getStatus().value()).isEqualTo(409));
        assertThat(count("SELECT count(*) FROM detalle_cobro WHERE obligacion_id IN (?,?) AND vigente", primera, segunda)).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM solicitud_cobro WHERE usuario_id=?", otro)).isZero();
    }

    @Test
    void closeWaitsForPaymentAndIncludesItInReconciliation() throws Exception {
        var results = holdTransactionAndContend(() -> cobros.registrarCobro(request(), UUID.randomUUID(), token),
                () -> turnos.cerrar(turnoId, new CierreTurnoRequest(new BigDecimal("13.50"), null), token));
        var closed = (TurnoCajaResponse) results.get(1);
        assertThat(closed.estado()).isEqualTo("CERRADO");
        assertThat(closed.totalEfectivo()).isEqualByComparingTo("13.50");
        assertThat(closed.diferenciaEfectivo()).isEqualByComparingTo("0");
    }

    @Test
    void paymentWaitsForClosingAndThenFailsWithoutWrites() throws Exception {
        var results = holdTransactionAndContend(
                () -> turnos.cerrar(turnoId, new CierreTurnoRequest(BigDecimal.ZERO, null), token),
                () -> catchThrowable(() -> cobros.registrarCobro(request(), UUID.randomUUID(), token)));
        assertThat(results.get(1)).isInstanceOfSatisfying(CobroException.class,
                e -> assertThat(e.getStatus().value()).isEqualTo(409));
        assertThat(payments()).isZero();
        assertThat(count("SELECT count(*) FROM solicitud_cobro WHERE usuario_id=?", actor)).isZero();
        assertThat(audits("REGISTRO_COBRO")).isZero();
    }

    @Test
    void simultaneousOpeningCannotCreateTwoOpenTurns() throws Exception {
        String newBox = "N-"+actor.toString().substring(0,16);
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Object> opening = () -> { start.await(10, TimeUnit.SECONDS);
                try { return turnos.abrir(new AperturaTurnoRequest(newBox), token); }
                catch (RuntimeException e) { return e; }
            };
            Future<Object> a = pool.submit(opening), b = pool.submit(opening);
            List<Object> outcomes = List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
            assertThat(outcomes.stream().filter(TurnoCajaResponse.class::isInstance).count()).isEqualTo(1);
            assertThat(outcomes.stream().filter(RuntimeException.class::isInstance).count()).isEqualTo(1);
            assertThat(count("SELECT count(*) FROM turno_caja WHERE caja=? AND estado='ABIERTO'", newBox.toUpperCase(java.util.Locale.ROOT))).isEqualTo(1);
        } finally { pool.shutdownNow(); assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue(); }
    }

    @Test
    void auditDatabaseFailureRollsBackPaymentDetailsStatesAndReservation() {
        jdbc.execute("""
                CREATE FUNCTION public.it_rechazar_auditoria() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    IF NEW.usuario_id = '%s'::uuid AND NEW.accion = 'REGISTRO_COBRO' THEN
                        RAISE EXCEPTION 'Fallo sintetico de auditoria';
                    END IF;
                    RETURN NEW;
                END; $$
                """.formatted(actor));
        jdbc.execute("CREATE TRIGGER it_fallo_auditoria BEFORE INSERT ON evento_auditoria FOR EACH ROW EXECUTE FUNCTION public.it_rechazar_auditoria()");
        UUID key = UUID.randomUUID();
        try {
            assertThatThrownBy(() -> cobros.registrarCobro(request(), key, token)).hasStackTraceContaining("Fallo sintetico de auditoria");
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS it_fallo_auditoria ON evento_auditoria");
            jdbc.execute("DROP FUNCTION IF EXISTS public.it_rechazar_auditoria()");
        }
        assertThat(payments()).isZero();
        assertThat(count("SELECT count(*) FROM detalle_cobro WHERE obligacion_id IN (?,?)", primera, segunda)).isZero();
        assertThat(count("SELECT count(*) FROM obligacion WHERE id IN (?,?) AND estado='PENDIENTE'", primera, segunda)).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM solicitud_cobro WHERE usuario_id=?", actor)).isZero();
        assertThat(audits("REGISTRO_COBRO")).isZero();
        assertThat(cobros.registrarCobro(request(), key, token).repetido()).isFalse();
    }

    private List<Object> holdTransactionAndContend(Callable<?> first, Callable<?> contender) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch written = new CountDownLatch(1), release = new CountDownLatch(1);
        try {
            Future<?> a = pool.submit(() -> new TransactionTemplate(manager).execute(status -> {
                try {
                    Object result = first.call();
                    written.countDown();
                    if (!release.await(15, TimeUnit.SECONDS)) throw new IllegalStateException("No se libero la transaccion de prueba");
                    return result;
                } catch (Exception e) { throw new IllegalStateException(e); }
            }));
            assertThat(written.await(10, TimeUnit.SECONDS)).isTrue();
            Future<?> b = pool.submit(contender);
            try {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (count("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND wait_event_type='Lock' AND pid<>pg_backend_pid()") == 0
                        && System.nanoTime() < deadline && !b.isDone()) {
                    Thread.sleep(20);
                }
                assertThat(count("SELECT count(*) FROM pg_stat_activity WHERE datname=current_database() AND wait_event_type='Lock' AND pid<>pg_backend_pid()"))
                        .as("La operacion concurrente debe esperar un bloqueo real de PostgreSQL").isPositive();
            } finally { release.countDown(); }
            return List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            pool.shutdownNow();
            assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private void rol(UUID id, String name) {
        jdbc.update("DELETE FROM usuario_rol WHERE usuario_id=?", id);
        jdbc.update("INSERT INTO usuario_rol (usuario_id,rol_id) SELECT ?,id FROM rol WHERE nombre=?", id, name);
    }

    private void obligacion(UUID id, String amount) {
        jdbc.update("INSERT INTO obligacion (id,persona_id,arancel_id,monto) VALUES (?,?,?,?)", id, persona, arancel, new BigDecimal(amount));
    }

    private CobroRequest request() {
        CobroRequest r = new CobroRequest();
        r.setPersonaId(persona); r.setTurnoCajaId(turnoId); r.setMedioPago("EFECTIVO");
        r.setImporte(new BigDecimal("13.50")); r.setObligacionesIds(List.of(primera, segunda));
        return r;
    }

    private Jwt token(UUID id) { return Jwt.withTokenValue("sintetico").header("alg","RS256").subject(id.toString()).build(); }
    private long count(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }
    private long payments() { return count("SELECT count(*) FROM cobro WHERE turno_caja_id=?", turnoId); }
    private long audits(String action) { return count("SELECT count(*) FROM evento_auditoria WHERE usuario_id=? AND accion=?", actor, action); }
    private void conflict(ThrowingCallable action, int status) {
        assertThatThrownBy(action).isInstanceOfSatisfying(CobroException.class, e -> assertThat(e.getStatus().value()).isEqualTo(status));
    }
}
