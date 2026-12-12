package com.colecturia.backend.integraciones.registropersonas;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@Service
public class GeneracionMensualidadService {

    private final JdbcTemplate jdbcTemplate;
    private final RegistroPersonasService registroPersonas;

    public GeneracionMensualidadService(
            JdbcTemplate jdbcTemplate,
            RegistroPersonasService registroPersonas) {

        this.jdbcTemplate = jdbcTemplate;
        this.registroPersonas = registroPersonas;
    }

    public MensualidadResultado generarMensualidad(
            String identificador,
            YearMonth periodo,
            LocalDate fechaVencimiento) {

        if (periodo == null || fechaVencimiento == null) {
            throw new IllegalArgumentException(
                    "Periodo y fecha de vencimiento requeridos"
            );
        }

        PersonaExternaDto persona =
                registroPersonas.consultarPersona(identificador);


        UUID personaId = buscarPersona(persona.identificador());

        String referencia = "MENSUALIDAD:" + periodo;

        MensualidadResultado existente =
                buscarExistente(personaId, referencia);

        if (existente != null) {
            return existente;
        }

        BigDecimal monto = persona.cuotaMensual();

        if (monto == null || monto.signum() < 0) {
            throw new IllegalStateException(
                    "Valor de mensualidad invalido"
            );
        }

        if (monto.signum() == 0) {
            return new MensualidadResultado(
                    null,
                    BigDecimal.ZERO.setScale(2),
                    "SIN_CUOTA",
                    referencia,
                    false
            );
        }

        monto = monto.setScale(2, RoundingMode.UNNECESSARY);

        if (monto.compareTo(
                new BigDecimal("99999999.99")) > 0) {
            throw new IllegalStateException(
                    "Monto fuera del rango permitido"
            );
        }

        UUID arancelId = buscarArancel();

        String sql = """
            INSERT INTO obligacion (
                persona_id,
                arancel_id,
                monto,
                estado,
                fecha_emision,
                fecha_vencimiento,
                referencia_origen,
                unidades
            )
            VALUES (?, ?, ?, 'PENDIENTE', NOW(), ?, ?, 1)
            ON CONFLICT (persona_id, referencia_origen)
            WHERE referencia_origen LIKE 'MENSUALIDAD:%'
            DO NOTHING
            RETURNING id, monto, estado
            """;

        List<MensualidadResultado> resultados =
                jdbcTemplate.query(
                        sql,
                        (rs, fila) -> new MensualidadResultado(
                                rs.getObject("id", UUID.class),
                                rs.getBigDecimal("monto"),
                                rs.getString("estado"),
                                referencia,
                                true
                        ),
                        personaId,
                        arancelId,
                        monto,
                        fechaVencimiento,
                        referencia
                );

        if (!resultados.isEmpty()) {
            return resultados.get(0);
        }

        // Otra instancia pudo registrar la mensualidad
        // mientras procesabamos la solicitud.

        existente = buscarExistente(personaId, referencia);

        if (existente != null) {
            return existente;
        }

        throw new IllegalStateException(
                "No se pudo recuperar la mensualidad"
        );
    }

    private UUID buscarPersona(String carnet) {

        String sql = """
            SELECT id
            FROM persona
            WHERE carnet = ?
            AND activo IS TRUE
            AND calidad = 'ESTUDIANTE'
            """;

        List<UUID> personas = jdbcTemplate.queryForList(
                sql,
                UUID.class,
                carnet
        );

        if (personas.size() != 1) {
            throw new IllegalStateException(
                    "Estudiante no registrado o inactivo en Colecturia"
            );
        }

        return personas.get(0);
    }

    private UUID buscarArancel() {

        String sql = """
            SELECT id
            FROM arancel
            WHERE nombre = 'Mensualidad'
            AND activo IS TRUE
            """;

        List<UUID> aranceles = jdbcTemplate.queryForList(
                sql,
                UUID.class
        );

        if (aranceles.size() != 1) {
            throw new IllegalStateException(
                    "Arancel de mensualidad no configurado correctamente"
            );
        }

        return aranceles.get(0);
    }

    private MensualidadResultado buscarExistente(
            UUID personaId,
            String referencia) {

        String sql = """
            SELECT id, monto, estado
            FROM obligacion
            WHERE persona_id = ?
            AND referencia_origen = ?
            """;

        List<MensualidadResultado> resultados =
                jdbcTemplate.query(
                        sql,
                        (rs, fila) -> new MensualidadResultado(
                                rs.getObject("id", UUID.class),
                                rs.getBigDecimal("monto"),
                                rs.getString("estado"),
                                referencia,
                                false
                        ),
                        personaId,
                        referencia
                );

        return resultados.isEmpty()
                ? null
                : resultados.get(0);
    }

    public record MensualidadResultado(
            UUID obligacionId,
            BigDecimal monto,
            String estado,
            String referencia,
            boolean creada
    ) {
    }
}