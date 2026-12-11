package com.colecturia.backend.integraciones;

import com.colecturia.backend.integraciones.biblioteca.MultaService;
import com.colecturia.backend.integraciones.biblioteca.RegistroMultaRequest;
import com.colecturia.backend.integraciones.solvencia.SolvenciaIntegracionService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRACIONES_POSTGRES", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.defer-datasource-initialization=false",
        "integraciones.biblioteca.api-key=it-bib-key",
        "integraciones.registro-personas.api-key=it-rp-key"
})
@ActiveProfiles({"postgres-integration", "dev-local"})
class IntegracionesBibliotecaPostgresIT {
    @Autowired
    WebApplicationContext context;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    MultaService multaService;
    @Autowired
    SolvenciaIntegracionService solvenciaService;
    @Autowired
    ObjectMapper json;

    MockMvc mvc;
    String carnetSolvente;
    String carnetInsolvente;
    UUID personaSolvente;
    UUID personaInsolvente;

    @BeforeEach
    void preparar() {
        mvc = webAppContextSetup(context).apply(springSecurity()).build();
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        carnetSolvente = "SOL-" + sufijo;
        carnetInsolvente = "INS-" + sufijo;
        personaSolvente = UUID.randomUUID();
        personaInsolvente = UUID.randomUUID();

        jdbc.update("INSERT INTO persona(id, carnet, nombre, calidad) VALUES (?, ?, ?, ?)",
                personaSolvente, carnetSolvente, "Estudiante Solvente IT", "ESTUDIANTE");
        jdbc.update("INSERT INTO persona(id, carnet, nombre, calidad) VALUES (?, ?, ?, ?)",
                personaInsolvente, carnetInsolvente, "Estudiante Insolvente IT", "ESTUDIANTE");

        UUID arancelMatricula = asegurarArancel("Matricula");
        UUID arancelMensualidad = asegurarArancel("Mensualidad");
        UUID arancelCarnet = asegurarArancel("Derecho de carnet");
        UUID arancelMulta = asegurarArancel("Multa de biblioteca");

        Integer tarifasMulta = jdbc.queryForObject(
                "SELECT count(*) FROM tarifa WHERE arancel_id = ? AND calidad = 'ESTUDIANTE'",
                Integer.class, arancelMulta);
        if (tarifasMulta == null || tarifasMulta == 0) {
            jdbc.update("INSERT INTO tarifa(id, arancel_id, monto, vigente_desde, calidad) VALUES (?, ?, ?, ?, ?)",
                    UUID.randomUUID(), arancelMulta, new BigDecimal("2.50"), LocalDate.now().minusDays(1), "ESTUDIANTE");
        }

        jdbc.update("INSERT INTO obligacion(id, persona_id, arancel_id, monto, estado) VALUES (?, ?, ?, ?, 'PENDIENTE')",
                UUID.randomUUID(), personaInsolvente, arancelMatricula, new BigDecimal("10.00"));
        jdbc.update("INSERT INTO obligacion(id, persona_id, arancel_id, monto, estado) VALUES (?, ?, ?, ?, 'PENDIENTE')",
                UUID.randomUUID(), personaInsolvente, arancelMensualidad, new BigDecimal("20.00"));
        jdbc.update("INSERT INTO obligacion(id, persona_id, arancel_id, monto, estado) VALUES (?, ?, ?, ?, 'PENDIENTE')",
                UUID.randomUUID(), personaInsolvente, arancelCarnet, new BigDecimal("5.00"));
    }

    @Test
    void flujoCompletoSolvenciaCompartidaYMultaIdempotenteEnPostgres() throws Exception {
        mvc.perform(get("/api/v1/integraciones/solvencia/" + carnetSolvente)
                        .header("X-API-Key", "it-bib-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solvente").value(true))
                .andExpect(jsonPath("$.totalDeuda").value(0.0))
                .andExpect(jsonPath("$.rubros").isEmpty());

        mvc.perform(get("/api/v1/integraciones/solvencia/" + carnetInsolvente)
                        .param("concepto", "MATRICULA,MENSUALIDAD,MULTA_BIBLIOTECA")
                        .header("X-API-Key", "it-rp-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solvente").value(false))
                .andExpect(jsonPath("$.totalDeuda").value(30.0))
                .andExpect(jsonPath("$.rubros.length()").value(2));

        String ref = "LOAN-" + UUID.randomUUID().toString().substring(0, 8);
        String key = UUID.randomUUID().toString();
        String cuerpo = json.writeValueAsString(new RegistroMultaRequest(carnetSolvente, "ESTUDIANTE", 3, ref));

        String resp = mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("X-API-Key", "it-bib-key")
                        .header("Idempotency-Key", key)
                        .contentType(APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotency-Replayed", "false"))
                .andExpect(jsonPath("$.monto").value(7.5))
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andReturn().getResponse().getContentAsString();

        String fineId = json.readTree(resp).get("fine_id").asString();

        mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("X-API-Key", "it-bib-key")
                        .header("Idempotency-Key", key)
                        .contentType(APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(jsonPath("$.fine_id").value(fineId));

        mvc.perform(post("/api/v1/integraciones/biblioteca/multas")
                        .header("X-API-Key", "it-bib-key")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/v1/integraciones/solvencia/" + carnetSolvente)
                        .param("concepto", "MULTA_BIBLIOTECA")
                        .header("X-API-Key", "it-rp-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solvente").value(false))
                .andExpect(jsonPath("$.totalDeuda").value(7.5))
                .andExpect(jsonPath("$.rubros[0].concepto").value("MULTA_BIBLIOTECA"));

        Integer filas = jdbc.queryForObject(
                "SELECT count(*) FROM obligacion WHERE referencia_origen = ?",
                Integer.class, "BIBLIOTECA:" + ref);
        assertThat(filas).isEqualTo(1);
    }

    @Test
    void solicitudesSimultaneasNoGeneranMultasDuplicadas() throws Exception {
        String ref = "LOAN-CONC-" + UUID.randomUUID().toString().substring(0, 8);
        String key = UUID.randomUUID().toString();
        RegistroMultaRequest req = new RegistroMultaRequest(carnetSolvente, "ESTUDIANTE", 4, ref);

        CountDownLatch listo = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<MultaService.ResultadoRegistroMulta> tarea = () -> {
                listo.countDown();
                iniciar.await();
                return multaService.registrarMulta(req, key);
            };
            Future<MultaService.ResultadoRegistroMulta> f1 = pool.submit(tarea);
            Future<MultaService.ResultadoRegistroMulta> f2 = pool.submit(tarea);
            listo.await();
            iniciar.countDown();

            var r1 = f1.get();
            var r2 = f2.get();
            assertThat(r1.multa().fine_id()).isEqualTo(r2.multa().fine_id());
            assertThat(List.of(r1.repetida(), r2.repetida())).containsExactlyInAnyOrder(false, true);

            Integer filas = jdbc.queryForObject(
                    "SELECT count(*) FROM obligacion WHERE referencia_origen = ?",
                    Integer.class, "BIBLIOTECA:" + ref);
            assertThat(filas).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    private UUID asegurarArancel(String nombre) {
        List<UUID> existentes = jdbc.queryForList(
                "SELECT id FROM arancel WHERE lower(btrim(nombre)) = lower(?) LIMIT 1",
                UUID.class, nombre);
        if (!existentes.isEmpty()) {
            return existentes.get(0);
        }
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO arancel(id, nombre, activo) VALUES (?, ?, TRUE)", id, nombre);
        return id;
    }
}
