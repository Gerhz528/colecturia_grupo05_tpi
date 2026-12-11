package com.colecturia.backend.integraciones.solvencia;

import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.integraciones.solvencia.SolvenciaIntegracionResponse.RubroSolvenciaDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio compartido de consulta de solvencia para Biblioteca y Registro de Personas.
 */
@Service
public class SolvenciaIntegracionService {
    private static final Map<String, ConceptoSolvencia> ARANCEL_A_CONCEPTO = Map.of(
            "matricula", ConceptoSolvencia.MATRICULA,
            "mensualidad", ConceptoSolvencia.MENSUALIDAD,
            "multa de biblioteca", ConceptoSolvencia.MULTA_BIBLIOTECA,
            "derecho de carnet", ConceptoSolvencia.CARNET,
            "carnet", ConceptoSolvencia.CARNET
    );

    private final JdbcTemplate jdbc;
    private final IdentificadorPersonaResolver identificadorResolver;

    public SolvenciaIntegracionService(JdbcTemplate jdbc, IdentificadorPersonaResolver identificadorResolver) {
        this.jdbc = jdbc;
        this.identificadorResolver = identificadorResolver;
    }

    @Transactional(readOnly = true)
    public SolvenciaIntegracionResponse consultarSolvencia(String identificador, List<String> conceptosSolicitados) {
        Set<ConceptoSolvencia> filtro = parsearConceptos(conceptosSolicitados);
        var persona = identificadorResolver.resolver(identificador);

        List<Map<String, Object>> filas = jdbc.queryForList("""
                SELECT a.nombre AS arancel_nombre, o.monto::numeric AS monto, o.estado
                FROM obligacion o
                JOIN arancel a ON a.id = o.arancel_id
                WHERE o.persona_id = ? AND o.estado = 'PENDIENTE'
                ORDER BY a.nombre, o.fecha_emision, o.id
                """, persona.id());

        List<RubroSolvenciaDto> rubros = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (Map<String, Object> fila : filas) {
            String nombreArancel = (String) fila.get("arancel_nombre");
            ConceptoSolvencia conceptoMapeado = mapearArancel(nombreArancel);

            if (!filtro.isEmpty() && (conceptoMapeado == null || !filtro.contains(conceptoMapeado))) {
                continue;
            }

            BigDecimal monto = extraerMonto(fila.get("monto"));
            String estado = fila.get("estado") == null ? "PENDIENTE" : fila.get("estado").toString();
            String conceptoSalida = conceptoMapeado != null ? conceptoMapeado.name() : nombreArancel;

            rubros.add(new RubroSolvenciaDto(conceptoSalida, monto, estado));
            total = total.add(monto);
        }

        BigDecimal totalNormalizado = total.setScale(2, RoundingMode.HALF_UP);
        return new SolvenciaIntegracionResponse(rubros.isEmpty(), totalNormalizado, List.copyOf(rubros));
    }

    private Set<ConceptoSolvencia> parsearConceptos(List<String> conceptosSolicitados) {
        if (conceptosSolicitados == null || conceptosSolicitados.isEmpty()) {
            return Set.of();
        }
        List<String> tokens = new ArrayList<>();
        for (String item : conceptosSolicitados) {
            if (item == null) {
                continue;
            }
            String[] partes = item.split(",", -1);
            if (conceptosSolicitados.size() == 1 && partes.length == 1 && partes[0].isBlank()) {
                return Set.of();
            }
            for (String parte : partes) {
                String limpio = parte.trim().toUpperCase(Locale.ROOT);
                if (limpio.isEmpty()) {
                    throw CobroException.invalid("concepto", "El parametro concepto no puede contener valores vacios.");
                }
                tokens.add(limpio);
            }
        }
        if (tokens.isEmpty()) {
            return Set.of();
        }
        if (tokens.contains("GENERAL")) {
            if (tokens.size() > 1) {
                throw CobroException.invalid("concepto",
                        "GENERAL no puede combinarse con otros filtros de concepto.");
            }
            return Set.of();
        }
        Set<ConceptoSolvencia> seleccionados = EnumSet.noneOf(ConceptoSolvencia.class);
        for (String token : new LinkedHashSet<>(tokens)) {
            try {
                seleccionados.add(ConceptoSolvencia.valueOf(token));
            } catch (IllegalArgumentException ex) {
                throw CobroException.invalid("concepto",
                        "Concepto desconocido: " + token
                                + ". Valores permitidos: GENERAL, MATRICULA, MENSUALIDAD, MULTA_BIBLIOTECA, CARNET.");
            }
        }
        return seleccionados;
    }

    private static ConceptoSolvencia mapearArancel(String nombreArancel) {
        if (nombreArancel == null) {
            return null;
        }
        String normalizado = normalizarTexto(nombreArancel);
        return ARANCEL_A_CONCEPTO.get(normalizado);
    }

    private static String normalizarTexto(String texto) {
        String sinAcentos = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static BigDecimal extraerMonto(Object valor) {
        if (valor == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal numero = valor instanceof BigDecimal bd ? bd : new BigDecimal(valor.toString());
        return numero.setScale(2, RoundingMode.HALF_UP);
    }

    public enum ConceptoSolvencia {
        MATRICULA,
        MENSUALIDAD,
        MULTA_BIBLIOTECA,
        CARNET
    }
}
