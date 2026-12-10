package com.colecturia.backend.controller;

import com.colecturia.backend.dto.CatalogoResponse;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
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

    @Test void catalogFiltersAndPaginationUseStoredRowsAndEscapeSearchWildcards() throws Exception {
        String prefijo="CAT-"+persona.toString().substring(0,8);
        UUID primero=UUID.randomUUID();
        jdbc.update("INSERT INTO arancel(id,nombre,descripcion,activo) VALUES (?,?,?,?)",primero,prefijo+" A 100%","Descripcion real",true);
        jdbc.update("INSERT INTO arancel(id,nombre,activo) VALUES (?,?,?)",UUID.randomUUID(),prefijo+" B normal",true);
        jdbc.update("INSERT INTO arancel(id,nombre,activo) VALUES (?,?,?)",UUID.randomUUID(),prefijo+" A 100x",false);
        jdbc.update("INSERT INTO arancel(id,nombre,activo) VALUES (?,?,?)",UUID.randomUUID(),prefijo+" C_100",false);
        jdbc.update("INSERT INTO arancel(id,nombre,activo) VALUES (?,?,?)",UUID.randomUUID(),prefijo+" Cx100",false);
        int cantidad=jdbc.queryForObject("SELECT count(*) FROM arancel",Integer.class);

        mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador)
                .param("busqueda",prefijo.toLowerCase()).param("estado","activos").param("tamanio","1"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.totalElementos").value(2)).andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].arancelId").value(primero.toString()))
                .andExpect(jsonPath("$.items[0].descripcion").value("Descripcion real"));
        mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador)
                .param("busqueda",prefijo).param("estado","ACTIVOS").param("tamanio","1").param("pagina","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].nombre").value(prefijo+" B normal"));
        mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador)
                .param("busqueda",prefijo).param("estado","INACTIVOS"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.items[0].activo").value(false));
        mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador)
                .param("busqueda",prefijo+" A 100%"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador)
                .param("busqueda",prefijo+" C_"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM arancel",Integer.class)).isEqualTo(cantidad);
        assertThat(jdbc.queryForObject("SELECT descripcion FROM arancel WHERE id=?",String.class,primero)).isEqualTo("Descripcion real");
    }

    @Test void tariffConsultationPreservesAmountsAndEvaluatesInclusiveDateBoundaries() throws Exception {
        UUID arancel=UUID.randomUUID(), vigente=UUID.randomUUID(), futura=UUID.randomUUID(), vencida=UUID.randomUUID();
        UUID abierta=UUID.randomUUID(), inconsistente=UUID.randomUUID();
        jdbc.update("INSERT INTO arancel(id,nombre,activo) VALUES (?,?,?)",arancel,"Catalogo de tarifas "+persona,false);
        insertarTarifa(vigente,arancel,"ESTUDIANTE","3.25","2026-12-10","2026-12-10");
        insertarTarifa(futura,arancel,"DOCENTE","5.50","2026-12-11",null);
        insertarTarifa(vencida,arancel,"EMPLEADO","4.00","2026-01-01","2026-12-09");
        insertarTarifa(abierta,arancel,null,"7.75","2026-01-01",null);
        insertarTarifa(inconsistente,arancel,"AUTORIDAD","9.00","2026-12-15","2026-12-01");

        String ruta="/api/v1/catalogo/aranceles/"+arancel+"/tarifas";
        String respuesta=mvc.perform(get(ruta).header("X-Operador-Local",operador).param("fecha","2026-12-10"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.totalElementos").value(5)).andExpect(jsonPath("$.arancel.activo").value(false))
                .andReturn().getResponse().getContentAsString();
        var datos=json.readValue(respuesta,CatalogoResponse.PaginaTarifas.class);
        assertThat(datos.fechaConsulta()).isEqualTo(LocalDate.of(2026,12,10));
        assertThat(datos.items()).filteredOn(t -> t.tarifaId().equals(vigente)).singleElement().satisfies(t -> {
            assertThat(t.monto()).isEqualByComparingTo("3.25");
            assertThat(t.calidad()).isEqualTo("ESTUDIANTE");
            assertThat(t.vigencia()).isEqualTo("VIGENTE");
        });
        assertThat(datos.items()).filteredOn(t -> t.tarifaId().equals(futura)).singleElement()
                .satisfies(t -> assertThat(t.vigencia()).isEqualTo("FUTURA"));
        assertThat(datos.items()).filteredOn(t -> t.tarifaId().equals(vencida)).singleElement()
                .satisfies(t -> assertThat(t.vigencia()).isEqualTo("VENCIDA"));
        assertThat(datos.items()).filteredOn(t -> t.tarifaId().equals(abierta)).singleElement().satisfies(t -> {
            assertThat(t.vigencia()).isEqualTo("VIGENTE"); assertThat(t.calidad()).isNull(); assertThat(t.vigenteHasta()).isNull();
        });
        assertThat(datos.items()).filteredOn(t -> t.tarifaId().equals(inconsistente)).singleElement()
                .satisfies(t -> assertThat(t.vigencia()).isEqualTo("INCONSISTENTE"));
        String siguiente=mvc.perform(get(ruta).header("X-Operador-Local",operador).param("fecha","2026-12-11"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var despues=json.readValue(siguiente,CatalogoResponse.PaginaTarifas.class);
        assertThat(despues.items()).filteredOn(t -> t.tarifaId().equals(vigente)).singleElement()
                .satisfies(t -> assertThat(t.vigencia()).isEqualTo("VENCIDA"));
        assertThat(despues.items()).filteredOn(t -> t.tarifaId().equals(futura)).singleElement()
                .satisfies(t -> assertThat(t.vigencia()).isEqualTo("VIGENTE"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM tarifa WHERE arancel_id=?",Integer.class,arancel)).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT monto FROM tarifa WHERE id=?",BigDecimal.class,vigente)).isEqualByComparingTo("3.25");
    }

    @Test void catalogRejectsInvalidFiltersAndOperatorsAndHandlesEmptyResults() throws Exception {
        mvc.perform(get("/api/v1/catalogo/aranceles")).andExpect(status().isBadRequest());
        for(UUID id:List.of(miembro,inactivo)) {
            mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",id)).andExpect(status().isForbidden());
        }
        for(String estado:List.of("OTRO","%")) {
            mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador).param("estado",estado))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error_code").value("ERR_REGLA_CAPTURA"));
        }
        mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador).param("tamanio","51"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador).param("pagina","-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/catalogo/aranceles/no-es-uuid/tarifas").header("X-Operador-Local",operador))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error_code").value("ERR_SOLICITUD_INVALIDA"));
        mvc.perform(get("/api/v1/catalogo/aranceles/"+UUID.randomUUID()+"/tarifas").header("X-Operador-Local",operador))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/catalogo/aranceles/"+UUID.randomUUID()+"/tarifas").header("X-Operador-Local",operador).param("fecha","2026-02-30"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/catalogo/aranceles").header("X-Operador-Local",operador).param("busqueda","VACIO-"+persona))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0)).andExpect(jsonPath("$.items.length()").value(0));
        UUID sinTarifas=UUID.randomUUID();
        jdbc.update("INSERT INTO arancel(id,nombre) VALUES (?,?)",sinTarifas,"Sin tarifas "+persona);
        mvc.perform(get("/api/v1/catalogo/aranceles/"+sinTarifas+"/tarifas").header("X-Operador-Local",operador))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0));
    }

    void insertarTarifa(UUID id, UUID arancel, String calidad, String monto, String desde, String hasta) {
        jdbc.update("INSERT INTO tarifa(id,arancel_id,calidad,monto,vigente_desde,vigente_hasta) VALUES (?,?,?,?,?,?)",
                id,arancel,calidad,new BigDecimal(monto),LocalDate.parse(desde),hasta==null?null:LocalDate.parse(hasta));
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
