package com.colecturia.backend.notificaciones;

import com.colecturia.backend.dto.AperturaTurnoRequest;
import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.RegistroCobroResult;
import com.colecturia.backend.service.CobroService;
import com.colecturia.backend.service.TurnoCajaService;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static com.colecturia.backend.notificaciones.ClienteMensajeriaTests.*;
import static org.assertj.core.api.Assertions.*;

/** Confirma operaciones solo en el cluster desechable verificado antes de crear registros. */
@EnabledIfEnvironmentVariable(named="RUN_CAJA_POSTGRES_ISOLATED", matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.NONE, properties={
        "spring.sql.init.mode=never", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.defer-datasource-initialization=false", "colecturia.notificaciones.habilitadas=false"
})
@ActiveProfiles("postgres-integration")
class NotificacionesPostgresIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired CobroService cobros;
    @Autowired TurnoCajaService turnos;
    @Autowired NotificacionRepository repositorio;
    @Autowired ProcesadorNotificaciones procesadorDesactivado;
    @Autowired PlatformTransactionManager manager;
    UUID persona, actor, usuarioTitular, arancel, obligacion, turno, clave;
    Jwt token;
    String correo;
    boolean aislado;
    HttpServer servidor;
    URI url;
    volatile int estadoHttp = 201;
    List<String> peticiones = new CopyOnWriteArrayList<>();

    @BeforeEach void preparar() throws Exception {
        String esperado = System.getenv("CAJA_ISOLATED_DATA_DIRECTORY");
        assertThat(esperado).isNotBlank().contains("pg-bloque2-");
        assertThat(Path.of(jdbc.queryForObject("SHOW data_directory", String.class)).toAbsolutePath().normalize())
                .isEqualTo(Path.of(esperado).toAbsolutePath().normalize());
        assertThat(jdbc.queryForObject("SELECT current_database()", String.class)).isEqualTo("colecturia_db");
        aislado = true;
        persona=UUID.randomUUID(); actor=UUID.randomUUID(); usuarioTitular=UUID.randomUUID();
        arancel=UUID.randomUUID(); obligacion=UUID.randomUUID(); clave=UUID.randomUUID();
        correo=usuarioTitular+"@example.org";
        String carnet="NF-"+persona.toString().substring(0,16);
        jdbc.update("INSERT INTO persona(id,carnet,nombre,calidad) VALUES (?,?,?,'ESTUDIANTE')", persona,carnet,"Titular de prueba");
        jdbc.update("INSERT INTO usuario(id,username,email) VALUES (?,?,?)",actor,"nf-"+actor,actor+"@example.invalid");
        jdbc.update("INSERT INTO usuario(id,username,email,persona_id) VALUES (?,?,?,?)",usuarioTitular,"nf-"+usuarioTitular,correo,persona);
        jdbc.update("INSERT INTO rol(nombre) VALUES ('COLECTOR') ON CONFLICT (nombre) DO NOTHING");
        jdbc.update("INSERT INTO usuario_rol(usuario_id,rol_id) SELECT ?,id FROM rol WHERE nombre='COLECTOR'",actor);
        jdbc.update("INSERT INTO arancel(id,nombre) VALUES (?,?)",arancel,"Concepto de notificaciones");
        jdbc.update("INSERT INTO obligacion(id,persona_id,arancel_id,monto,estado) VALUES (?,?,?,4.25,'PENDIENTE')",obligacion,persona,arancel);
        token=Jwt.withTokenValue("sintetico").header("alg","RS256").subject(actor.toString()).build();
        turno=turnos.abrir(new AperturaTurnoRequest(carnet),token).turnoCajaId();
        servidor=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        servidor.createContext("/send",intercambio -> {
            peticiones.add(new String(intercambio.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            String cuerpo=estadoHttp==503 ? "{\"error\":\"Temporal\"}" :
                    "{\"ok\":true,\"id_mensaje\":\"mensaje-prueba\",\"origen\":\"Colecturia\",\"deduplicated\":true}";
            byte[] datos=cuerpo.getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(estadoHttp,datos.length);
            intercambio.getResponseBody().write(datos);
            intercambio.close();
        });
        servidor.start();
        url=URI.create("http://127.0.0.1:"+servidor.getAddress().getPort()+"/send");
    }

    @AfterEach void limpiar() {
        if(servidor!=null) servidor.stop(0);
        if(!aislado || persona==null) return;
        jdbc.update("DELETE FROM notificacion WHERE persona_id=?",persona);
        jdbc.update("DELETE FROM evento_auditoria WHERE usuario_id=?",actor);
        jdbc.update("DELETE FROM solicitud_cobro WHERE usuario_id=?",actor);
        jdbc.update("DELETE FROM detalle_cobro WHERE cobro_id IN (SELECT id FROM cobro WHERE persona_id=?)",persona);
        jdbc.update("DELETE FROM cobro WHERE persona_id=?",persona);
        jdbc.update("DELETE FROM obligacion WHERE persona_id=?",persona);
        jdbc.update("DELETE FROM turno_caja WHERE abierto_por=?",actor);
        jdbc.update("DELETE FROM usuario_rol WHERE usuario_id=?",actor);
        jdbc.update("DELETE FROM usuario WHERE persona_id=? OR id=?",persona,actor);
        jdbc.update("DELETE FROM persona WHERE id=?",persona);
        jdbc.update("DELETE FROM arancel WHERE id=?",arancel);
    }

    RegistroCobroResult cobrar() {
        var solicitud=new CobroRequest();
        solicitud.setPersonaId(persona); solicitud.setTurnoCajaId(turno);
        solicitud.setObligacionesIds(List.of(obligacion)); solicitud.setMedioPago("EFECTIVO");
        solicitud.setImporte(new BigDecimal("4.25"));
        return cobros.registrarCobro(solicitud,clave,token);
    }

    ProcesadorNotificaciones procesador(int maxIntentos) {
        var configuracion=propiedades(url,true,maxIntentos,1,Duration.ofSeconds(2));
        return new ProcesadorNotificaciones(configuracion,repositorio,
                new ClienteMensajeria(configuracion,JSON,HttpClient.newHttpClient()));
    }

    String estado() { return jdbc.queryForObject("SELECT estado FROM notificacion WHERE persona_id=?",String.class,persona); }
    void vencerEspera() { jdbc.update("UPDATE notificacion SET proximo_intento_en=clock_timestamp()-interval '1 second' WHERE persona_id=?",persona); }
    void vencerReserva() { jdbc.update("UPDATE notificacion SET reservada_hasta=clock_timestamp()-interval '1 second' WHERE persona_id=?",persona); }

    @Test void newPaymentQueuesOneSnapshotForItsHolderAndReplayDoesNotCreateAnother() {
        var primero=cobrar();
        assertThat(cobrar().repetido()).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notificacion WHERE persona_id=?",Integer.class,persona)).isEqualTo(1);
        assertThat(estado()).isEqualTo("PENDIENTE");
        assertThat(jdbc.queryForObject("SELECT destinatario FROM notificacion WHERE persona_id=?",String.class,persona)).isEqualTo(correo);
        assertThat(jdbc.queryForObject("SELECT clave_idempotencia FROM notificacion WHERE persona_id=?",String.class,persona))
                .isEqualTo("colecturia-cobro-"+primero.comprobante().getCobroId());
        assertThat(jdbc.queryForObject("SELECT enviada_en FROM notificacion WHERE persona_id=?",Object.class,persona)).isNull();
        assertThat(procesadorDesactivado.procesarLote()).isZero();
        assertThat(peticiones).isEmpty();
    }

    @Test void rollbackRemovesPaymentDetailsReservationAndNotificationTogether() {
        new TransactionTemplate(manager).executeWithoutResult(tx -> { cobrar(); tx.setRollbackOnly(); });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cobro WHERE persona_id=?",Integer.class,persona)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notificacion WHERE persona_id=?",Integer.class,persona)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM solicitud_cobro WHERE usuario_id=?",Integer.class,actor)).isZero();
        assertThat(jdbc.queryForObject("SELECT estado FROM obligacion WHERE id=?",String.class,obligacion)).isEqualTo("PENDIENTE");
        assertThat(peticiones).isEmpty();
    }

    @Test void acceptedNotificationPersistsExternalIdWithoutClaimingMailboxDelivery() {
        cobrar();
        assertThat(procesador(3).procesarLote()).isEqualTo(1);
        assertThat(estado()).isEqualTo("ACEPTADA");
        assertThat(jdbc.queryForObject("SELECT id_mensaje FROM notificacion WHERE persona_id=?",String.class,persona)).isEqualTo("mensaje-prueba");
        assertThat(jdbc.queryForObject("SELECT enviada_en IS NOT NULL FROM notificacion WHERE persona_id=?",Boolean.class,persona)).isTrue();
        assertThat(procesador(3).procesarLote()).isZero();
        assertThat(peticiones).hasSize(1);
    }

    @Test void temporaryFailurePreservesPaymentAndRetriesTheExactSnapshotAndKey() {
        cobrar(); estadoHttp=503;
        procesador(3).procesarLote();
        assertThat(estado()).isEqualTo("REINTENTO");
        assertThat(jdbc.queryForObject("SELECT estado FROM obligacion WHERE id=?",String.class,obligacion)).isEqualTo("PAGADA");
        assertThat(procesador(3).procesarLote()).isZero();
        jdbc.update("UPDATE usuario SET email=? WHERE id=?","cambiado@example.org",usuarioTitular);
        vencerEspera(); estadoHttp=200;
        procesador(3).procesarLote();
        assertThat(estado()).isEqualTo("ACEPTADA");
        assertThat(peticiones).hasSize(2);
        assertThat(peticiones.get(1)).isEqualTo(peticiones.get(0));
        assertThat(JSON.readTree(peticiones.get(1)).path("destinatario").asText()).isEqualTo(correo);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cobro WHERE persona_id=?",Integer.class,persona)).isEqualTo(1);
    }

    @ParameterizedTest @ValueSource(ints={401,409,415,422})
    void permanentErrorsBlockTheNoticeWithoutReversingThePayment(int codigo) {
        cobrar(); estadoHttp=codigo;
        procesador(3).procesarLote();
        assertThat(estado()).isEqualTo("BLOQUEADA");
        assertThat(procesador(3).procesarLote()).isZero();
        assertThat(jdbc.queryForObject("SELECT estado FROM obligacion WHERE id=?",String.class,obligacion)).isEqualTo("PAGADA");
        assertThat(peticiones).hasSize(1);
    }

    @ParameterizedTest @ValueSource(strings={"sin_usuario","inactivo","ambiguo","correo_tecnico"})
    void unresolvedRecipientNeverFallsBackToTheCashier(String caso) {
        if(caso.equals("sin_usuario")) jdbc.update("DELETE FROM usuario WHERE id=?",usuarioTitular);
        if(caso.equals("inactivo")) jdbc.update("UPDATE usuario SET activo=false WHERE id=?",usuarioTitular);
        if(caso.equals("correo_tecnico")) jdbc.update("UPDATE usuario SET email='operador@colecturia.invalid' WHERE id=?",usuarioTitular);
        if(caso.equals("ambiguo")) {
            UUID extra=UUID.randomUUID();
            jdbc.update("INSERT INTO usuario(id,username,email,persona_id) VALUES (?,?,?,?)",extra,"nf-"+extra,extra+"@example.org",persona);
        }
        cobrar();
        assertThat(estado()).isEqualTo("BLOQUEADA");
        assertThat(procesador(3).procesarLote()).isZero();
        assertThat(peticiones).isEmpty();
    }

    @Test void onlyOneNodeCanReserveTheSameNotice() throws Exception {
        cobrar();
        var ejecutor=Executors.newFixedThreadPool(2);
        var salida=new CountDownLatch(1);
        try {
            var primero=ejecutor.submit(() -> { salida.await(); return repositorio.reservar(Duration.ofSeconds(30),3,""); });
            var segundo=ejecutor.submit(() -> { salida.await(); return repositorio.reservar(Duration.ofSeconds(30),3,""); });
            salida.countDown();
            long reservas=List.of(primero.get(5,TimeUnit.SECONDS),segundo.get(5,TimeUnit.SECONDS)).stream().filter(java.util.Optional::isPresent).count();
            assertThat(reservas).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT intentos FROM notificacion WHERE persona_id=?",Integer.class,persona)).isEqualTo(1);
        } finally { ejecutor.shutdownNow(); }
    }

    @Test void expiredReservationIsRecoveredAndOldOwnerCannotOverwriteTheNewResult() {
        cobrar();
        var anterior=repositorio.reservar(Duration.ofSeconds(30),3,"").orElseThrow();
        vencerReserva();
        var actual=repositorio.reservar(Duration.ofSeconds(30),3,"").orElseThrow();
        assertThat(actual.clave()).isEqualTo(anterior.clave());
        assertThat(actual.reservaId()).isNotEqualTo(anterior.reservaId());
        var aceptada=new ClienteMensajeria.Resultado(true,false,"id-confirmado",201,null);
        assertThat(repositorio.completar(anterior,aceptada,3,Duration.ZERO)).isFalse();
        assertThat(repositorio.completar(actual,aceptada,3,Duration.ZERO)).isTrue();
        assertThat(estado()).isEqualTo("ACEPTADA");
    }

    @Test void retriesStopAtTheConfiguredLimitIncludingAnAbandonedLastAttempt() {
        cobrar(); estadoHttp=503;
        procesador(1).procesarLote();
        assertThat(estado()).isEqualTo("AGOTADA");
        assertThat(procesador(1).procesarLote()).isZero();
        jdbc.update("UPDATE notificacion SET estado='PENDIENTE',intentos=0,proximo_intento_en=clock_timestamp() WHERE persona_id=?",persona);
        repositorio.reservar(Duration.ofSeconds(30),1,"").orElseThrow();
        vencerReserva();
        assertThat(repositorio.reservar(Duration.ofSeconds(30),1,"")).isEmpty();
        assertThat(estado()).isEqualTo("AGOTADA");
    }

    @Test void noticeOfAPaymentAlreadyAnnulledBeforeDispatchIsCancelled() {
        UUID pago=cobrar().comprobante().getCobroId();
        jdbc.update("UPDATE cobro SET anulado=localtimestamp WHERE id=?",pago);
        assertThat(procesador(3).procesarLote()).isZero();
        assertThat(estado()).isEqualTo("CANCELADA");
        assertThat(peticiones).isEmpty();
    }

    @Test void migrationRetainsLegacyDataAndDoesNotQueueHistoricalNotifications() {
        var historica=jdbc.queryForMap("SELECT * FROM notificacion WHERE id='00000000-0000-4000-8000-000000000704'");
        assertThat(historica.get("estado")).isEqualTo("HISTORICA");
        assertThat(historica.get("mensaje")).isEqualTo("Aviso historico conservado");
        assertThat(historica.get("enviada_en").toString()).startsWith("2026-01-02 03:04:05");
        assertThat(historica.get("cobro_id")).isNull();
        assertThat(procesador(3).procesarLote()).isZero();
        assertThat(peticiones).isEmpty();
    }

    @Test void recipientRestrictionLeavesOtherNoticesPendingWithoutConsumingAttempts() {
        cobrar();
        assertThat(repositorio.reservar(Duration.ofSeconds(30),3,"otro@example.org")).isEmpty();
        assertThat(estado()).isEqualTo("PENDIENTE");
        assertThat(jdbc.queryForObject("SELECT intentos FROM notificacion WHERE persona_id=?",Integer.class,persona)).isZero();
        assertThat(repositorio.reservar(Duration.ofSeconds(30),3,correo.toUpperCase())).isPresent();
    }
}
