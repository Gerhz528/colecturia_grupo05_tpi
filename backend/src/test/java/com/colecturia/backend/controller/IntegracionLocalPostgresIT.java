package com.colecturia.backend.controller;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@EnabledIfEnvironmentVariable(named="RUN_CAJA_POSTGRES_ISOLATED", matches="true")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.MOCK, properties={
        "spring.sql.init.mode=never", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.defer-datasource-initialization=false"
})
@ActiveProfiles({"postgres-integration", "dev-local"})
@Transactional @Rollback
class IntegracionLocalPostgresIT {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    MockMvc mvc;
    UUID operador, otro, inactivo, miembro, persona, obligacion;
    String carnet, caja;

    @BeforeEach void preparar() {
        String expected = System.getenv("CAJA_ISOLATED_DATA_DIRECTORY");
        assertThat(expected).isNotBlank().contains("pg-bloque2-");
        assertThat(Path.of(jdbc.queryForObject("SHOW data_directory",String.class)).toAbsolutePath().normalize())
                .isEqualTo(Path.of(expected).toAbsolutePath().normalize());
        assertThat(jdbc.queryForObject("SELECT current_database()",String.class)).isEqualTo("colecturia_db");
        mvc = webAppContextSetup(context).apply(springSecurity()).build();
        operador=UUID.randomUUID(); otro=UUID.randomUUID(); inactivo=UUID.randomUUID(); miembro=UUID.randomUUID();
        persona=UUID.randomUUID(); obligacion=UUID.randomUUID(); UUID arancel=UUID.randomUUID();
        carnet="L-"+persona.toString().substring(0,16); caja="L-"+operador.toString().substring(0,16);
        jdbc.update("INSERT INTO persona(id,carnet,nombre,calidad) VALUES (?,?,?,?)",persona,carnet,"Persona de integracion local","ESTUDIANTE");
        for (String rol:List.of("COLECTOR","MIEMBRO")) jdbc.update("INSERT INTO rol(nombre) VALUES (?) ON CONFLICT(nombre) DO NOTHING",rol);
        for (UUID id:List.of(operador,otro,inactivo,miembro)) {
            jdbc.update("INSERT INTO usuario(id,username,email,activo) VALUES (?,?,?,?)",id,"local-"+id,id+"@example.invalid",!id.equals(inactivo));
            jdbc.update("INSERT INTO usuario_rol(usuario_id,rol_id) SELECT ?,id FROM rol WHERE nombre=?",id,id.equals(miembro)?"MIEMBRO":"COLECTOR");
        }
        jdbc.update("INSERT INTO arancel(id,nombre) VALUES (?,?)",arancel,"Arancel de integracion");
        jdbc.update("INSERT INTO obligacion(id,persona_id,arancel_id,monto) VALUES (?,?,?,?)",obligacion,persona,arancel,new BigDecimal("5.25"));
    }

    @Test void completeHttpFlowPersistsPaymentRetriesPdfQrAndCashClosingWithoutLogin() throws Exception {
        String turno = abrir();
        mvc.perform(get("/api/v1/estado-cuenta").param("carnet",carnet.toLowerCase()).header("X-Operador-Local",operador))
                .andExpect(status().isOk()).andExpect(jsonPath("$.personaId").value(persona.toString()))
                .andExpect(jsonPath("$.totalDeuda").value(5.25));
        String clave=UUID.randomUUID().toString(); String cuerpo=cobro(turno);
        String respuesta=mvc.perform(post("/api/v1/cobros").header("X-Operador-Local",operador).header("Idempotency-Key",clave)
                .contentType(APPLICATION_JSON).content(cuerpo)).andExpect(status().isCreated())
                .andExpect(header().string("Idempotency-Replayed","false")).andReturn().getResponse().getContentAsString();
        Map<?,?> pago=json.readValue(respuesta,Map.class); String id=pago.get("cobroId").toString(); String qr=pago.get("codigoQr").toString();
        mvc.perform(post("/api/v1/cobros").header("X-Operador-Local",operador).header("Idempotency-Key",clave)
                .contentType(APPLICATION_JSON).content(cuerpo)).andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed","true")).andExpect(jsonPath("$.cobroId").value(id));
        mvc.perform(get("/api/v1/cobros").param("carnet",carnet).header("X-Operador-Local",operador))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.items[0].cobroId").value(id));
        byte[] pdf=mvc.perform(get("/api/v1/cobros/"+id+"/pdf").header("X-Operador-Local",operador))
                .andExpect(status().isOk()).andExpect(content().contentType("application/pdf")).andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf,0,4,java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        mvc.perform(get("/api/v1/public/qr/"+qr)).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("VALIDO"))
                .andExpect(jsonPath("$.importe").value(5.25));
        mvc.perform(get("/api/v1/solvencia/"+persona).header("X-Operador-Local",operador))
                .andExpect(status().isOk()).andExpect(jsonPath("$.solvente").value(true));
        mvc.perform(post("/api/v1/turnos-caja/"+turno+"/cierre").header("X-Operador-Local",operador)
                .contentType(APPLICATION_JSON).content("{\"efectivoContado\":5.25,\"observacion\":\"\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CERRADO"))
                .andExpect(jsonPath("$.diferenciaEfectivo").value(0));
        mvc.perform(get("/api/v1/turnos-caja/"+turno).header("X-Operador-Local",operador))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CERRADO"));
        assertThat(jdbc.queryForObject("SELECT estado FROM obligacion WHERE id=?",String.class,obligacion)).isEqualTo("PAGADA");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM detalle_cobro WHERE obligacion_id=?",Integer.class,obligacion)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT usuario_id FROM evento_auditoria WHERE entidad_id=? AND accion='REGISTRO_COBRO'",UUID.class,UUID.fromString(id))).isEqualTo(operador);
    }

    @Test void operatorListUsesOnlyExistingActiveCashiers() throws Exception {
        var respuesta=mvc.perform(get("/api/v1/local/operadores")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var lista=json.readValue(respuesta,List.class);
        var ids=lista.stream().map(fila -> ((Map<?,?>)fila).get("id").toString()).toList();
        assertThat(ids).contains(operador.toString(),otro.toString()).doesNotContain(inactivo.toString(),miembro.toString());
        mvc.perform(post("/api/v1/turnos-caja").contentType(APPLICATION_JSON).content(json.writeValueAsString(Map.of("caja",caja))))
                .andExpect(status().isBadRequest());
        for(UUID id:List.of(inactivo,miembro)) mvc.perform(post("/api/v1/turnos-caja").header("X-Operador-Local",id)
                .contentType(APPLICATION_JSON).content(json.writeValueAsString(Map.of("caja",caja)))).andExpect(status().isForbidden());
    }

    @Test void localSelectionDoesNotAllowUsingAnotherCashiersTurn() throws Exception {
        String turno=abrir();
        mvc.perform(get("/api/v1/turnos-caja/"+turno).header("X-Operador-Local",otro)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/cobros").header("X-Operador-Local",otro).header("Idempotency-Key",UUID.randomUUID())
                .contentType(APPLICATION_JSON).content(cobro(turno))).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cobro WHERE turno_caja_id=?",Integer.class,UUID.fromString(turno))).isZero();
    }

    @Test void searchAndPaginationErrorsAreJsonAndDoNotReturnInventedData() throws Exception {
        mvc.perform(get("/api/v1/estado-cuenta").param("carnet","NO-EXISTE").header("X-Operador-Local",operador))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.error_code").value("ERR_RECURSO_NO_ENCONTRADO"));
        mvc.perform(get("/api/v1/cobros").param("tamanio","1000").header("X-Operador-Local",operador))
                .andExpect(status().isBadRequest());
    }

    String abrir() throws Exception {
        String respuesta=mvc.perform(post("/api/v1/turnos-caja").header("X-Operador-Local",operador).contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("caja",caja)))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readValue(respuesta,Map.class).get("turnoCajaId").toString();
    }
    String cobro(String turno) {
        return json.writeValueAsString(Map.of("personaId",persona,"turnoCajaId",turno,"medioPago","EFECTIVO",
                "obligacionesIds",List.of(obligacion),"importe",new BigDecimal("5.25")));
    }
}
