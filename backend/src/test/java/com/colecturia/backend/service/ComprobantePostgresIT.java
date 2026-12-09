package com.colecturia.backend.service;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.exception.CobroException;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_CAJA_POSTGRES_ISOLATED", matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.NONE, properties={
        "spring.sql.init.mode=never", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.defer-datasource-initialization=false"
})
@ActiveProfiles("postgres-integration")
@Transactional @Rollback
class ComprobantePostgresIT {
    @Autowired private ComprobanteService service;
    @Autowired private CobroService cobros;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager em;
    private UUID persona, otraPersona, colector, miembro, ajeno, arancel, obligacion, turno;
    private ComprobanteResponse pago;

    @BeforeEach void fixtures() {
        String expected=System.getenv("CAJA_ISOLATED_DATA_DIRECTORY");
        assertThat(expected).isNotBlank().contains("pg-bloque2-");
        assertThat(Path.of(jdbc.queryForObject("SHOW data_directory",String.class)).toAbsolutePath().normalize())
                .isEqualTo(Path.of(expected).toAbsolutePath().normalize());
        assertThat(jdbc.queryForObject("SELECT current_database()",String.class)).isEqualTo("colecturia_db");
        assertThat(TestTransaction.isFlaggedForRollback()).isTrue();
        persona=UUID.randomUUID(); otraPersona=UUID.randomUUID(); colector=UUID.randomUUID(); miembro=UUID.randomUUID();
        ajeno=UUID.randomUUID(); arancel=UUID.randomUUID(); obligacion=UUID.randomUUID(); turno=UUID.randomUUID();
        for (UUID id:List.of(persona,otraPersona)) {
            jdbc.update("INSERT INTO persona (id,carnet,nombre,calidad) VALUES (?,?,?,?)",id,
                    "B3-"+id.toString().substring(0,16),"María José de prueba","ESTUDIANTE");
        }
        for (UUID id:List.of(colector,miembro,ajeno)) {
            jdbc.update("INSERT INTO usuario (id,username,email,persona_id) VALUES (?,?,?,?)",id,
                    "b3-"+id,id+"@example.invalid",id.equals(miembro)?persona:otraPersona);
        }
        for (String role:List.of("COLECTOR","MIEMBRO")) jdbc.update("INSERT INTO rol(nombre) VALUES (?) ON CONFLICT(nombre) DO NOTHING",role);
        rol(colector,"COLECTOR"); rol(miembro,"MIEMBRO"); rol(ajeno,"MIEMBRO");
        jdbc.update("INSERT INTO arancel(id,nombre) VALUES (?,?)",arancel,"Carné universitario de prueba");
        jdbc.update("INSERT INTO obligacion(id,persona_id,arancel_id,monto) VALUES (?,?,?,?)",obligacion,persona,arancel,new BigDecimal("13.50"));
        jdbc.update("INSERT INTO turno_caja(id,caja,fecha,abierto_por) VALUES (?,?,?,?)",turno,
                "B3-"+turno.toString().substring(0,16),LocalDate.now(),colector);
        CobroRequest request=new CobroRequest(); request.setPersonaId(persona);request.setTurnoCajaId(turno);
        request.setObligacionesIds(List.of(obligacion));request.setMedioPago("EFECTIVO");request.setImporte(new BigDecimal("13.50"));
        pago=cobros.registrarCobro(request,UUID.randomUUID(),token(colector)).comprobante();
        em.clear();
    }

    @AfterEach void rollbackAndCheck() {
        if(TestTransaction.isActive()) { TestTransaction.flagForRollback();TestTransaction.end(); }
        if(persona!=null) assertThat(count("SELECT count(*) FROM persona WHERE id=?",persona)).isZero();
        if(pago!=null) {
            assertThat(count("SELECT count(*) FROM cobro WHERE id=?",pago.getCobroId())).isZero();
            assertThat(count("SELECT count(*) FROM evento_auditoria WHERE entidad_id=?",pago.getCobroId())).isZero();
            assertThat(count("SELECT count(*) FROM solicitud_cobro WHERE cobro_id=?",pago.getCobroId())).isZero();
        }
    }

    @Test void memberReadsOwnReceiptAndQrUsesOriginalSnapshotDespiteLaterChanges() {
        jdbc.update("UPDATE persona SET nombre='Nombre posterior' WHERE id=?",persona);
        jdbc.update("UPDATE arancel SET nombre='Concepto posterior' WHERE id=?",arancel); em.clear();
        var receipt=service.consultar(pago.getCobroId(),token(miembro));
        assertThat(receipt.nombrePersona()).isEqualTo("María José de prueba");
        assertThat(receipt.detalles().get(0).getArancel()).isEqualTo("Carné universitario de prueba");
        assertThat(receipt.total()).isEqualByComparingTo("13.50");
        var publicQr=service.verificar(pago.getCodigoQr());
        assertThat(publicQr).containsEntry("estado","VALIDO").containsEntry("cobro_id",pago.getCobroId())
                .containsEntry("importe",new BigDecimal("13.50"));
        assertThat(publicQr).doesNotContainKeys("titular_nombre","titular_correo");
        assertThat(count("SELECT count(*) FROM evento_auditoria WHERE entidad_id=? AND accion='CONSULTA_QR' AND usuario_id IS NULL",pago.getCobroId())).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM cobro WHERE turno_caja_id=?",turno)).isEqualTo(1);
    }

    @Test void otherMemberInactiveUserAndUnauthorizedRoleCannotReadOrDownload() {
        forbidden(() -> service.consultar(pago.getCobroId(),token(ajeno)),403);
        forbidden(() -> service.descargar(pago.getCobroId(),token(ajeno)),403);
        forbidden(() -> service.consultar(pago.getCobroId(),null),401);
        jdbc.update("UPDATE usuario SET activo=false WHERE id=?",miembro);em.clear();
        forbidden(() -> service.consultar(pago.getCobroId(),token(miembro)),403);
        jdbc.update("UPDATE usuario SET activo=true,persona_id=NULL WHERE id=?",miembro);em.clear();
        forbidden(() -> service.consultar(pago.getCobroId(),token(miembro)),403);
        jdbc.update("DELETE FROM usuario_rol WHERE usuario_id=?",colector);
        forbidden(() -> service.consultar(pago.getCobroId(),token(colector)),403);
    }

    @Test void collectorMayConsultReceiptWithoutBeingItsHolder() {
        assertThat(service.consultar(pago.getCobroId(),token(colector)).cobroId()).isEqualTo(pago.getCobroId());
    }

    @Test void annulledQrReturnsOnlyThreeFieldsAndPdfIsRejected() {
        LocalDateTime cancellation=LocalDateTime.of(2026,12,9,10,30);
        jdbc.update("UPDATE cobro SET anulado=? WHERE id=?",cancellation,pago.getCobroId());em.clear();
        var response=service.verificar(pago.getCodigoQr());
        assertThat(response).containsOnlyKeys("qr","estado","anulado").containsEntry("estado","ANULADO")
                .containsEntry("anulado","2026-12-09T10:30-06:00");
        assertThat(service.consultar(pago.getCobroId(),token(miembro)).estado()).isEqualTo("ANULADO");
        forbidden(() -> service.descargar(pago.getCobroId(),token(miembro)),409);
    }

    @Test void pdfDownloadAndReprintKeepOriginalContentAndDoNotCreateCharges() throws Exception {
        for(int i=0;i<2;i++) {
            byte[] bytes=service.descargar(pago.getCobroId(),token(miembro));
            try(var doc=Loader.loadPDF(bytes)) {
                assertThat(new PDFTextStripper().getText(doc)).contains(pago.getCobroId().toString(),
                        pago.getCodigoQr().toString(),"María José de prueba","13.50");
            }
        }
        assertThat(count("SELECT count(*) FROM cobro WHERE turno_caja_id=?",turno)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM detalle_cobro WHERE cobro_id=?",pago.getCobroId())).isEqualTo(1);
    }

    @Test void missingReceiptAndUnregisteredQrReturn404() {
        forbidden(() -> service.consultar(UUID.randomUUID(),token(colector)),404);
        forbidden(() -> service.verificar(UUID.randomUUID()),404);
        assertThat(count("SELECT count(*) FROM evento_auditoria WHERE entidad_id=? AND accion='CONSULTA_QR'",pago.getCobroId())).isZero();
    }

    @Test void legacyPaymentWithoutSnapshotKeepsPersistedAmountsAndQr() {
        jdbc.update("DELETE FROM solicitud_cobro WHERE cobro_id=?",pago.getCobroId());em.clear();
        var response=service.consultar(pago.getCobroId(),token(miembro));
        assertThat(response.total()).isEqualByComparingTo("13.50");
        assertThat(response.codigoQr()).isEqualTo(pago.getCodigoQr());
        assertThat(count("SELECT count(*) FROM solicitud_cobro WHERE cobro_id=?",pago.getCobroId())).isZero();
    }

    private void rol(UUID user,String role) {
        jdbc.update("INSERT INTO usuario_rol(usuario_id,rol_id) SELECT ?,id FROM rol WHERE nombre=?",user,role);
    }
    private Jwt token(UUID id) { return Jwt.withTokenValue("sintetico").header("alg","RS256").subject(id.toString()).build(); }
    private long count(String sql,Object... args) { return jdbc.queryForObject(sql,Long.class,args); }
    private void forbidden(org.assertj.core.api.ThrowableAssert.ThrowingCallable call,int status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CobroException.class,e->assertThat(e.getStatus().value()).isEqualTo(status));
    }
}
