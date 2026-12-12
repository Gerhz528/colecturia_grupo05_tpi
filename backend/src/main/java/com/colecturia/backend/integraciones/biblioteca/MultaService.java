package com.colecturia.backend.integraciones.biblioteca;

import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.integraciones.solvencia.IdentificadorPersonaResolver;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registra multas de Biblioteca como obligaciones pendientes con idempotencia y proteccion concurrente.
 */
@Service
public class MultaService {
    private static final String PREFIJO_BIBLIOTECA = "BIBLIOTECA:";
    private static final String NOMBRE_ARANCEL_MULTA = "Multa de biblioteca";
    private static final ZoneId ZONA = ZoneId.of("America/El_Salvador");
    private static final int DIAS_VENCIMIENTO_MULTA = 30;
    private static final int MAX_IDEMPOTENCY_KEY = 115;

    private final JdbcTemplate jdbc;
    private final IdentificadorPersonaResolver identificadorResolver;

    public MultaService(JdbcTemplate jdbc, IdentificadorPersonaResolver identificadorResolver) {
        this.jdbc = jdbc;
        this.identificadorResolver = identificadorResolver;
    }

    @Transactional
    public ResultadoRegistroMulta registrarMulta(RegistroMultaRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw CobroException.invalid("Idempotency-Key", "El encabezado Idempotency-Key es obligatorio.");
        }
        String claveLimpia = idempotencyKey.trim();
        if (claveLimpia.length() > MAX_IDEMPOTENCY_KEY) {
            throw CobroException.invalid("Idempotency-Key",
                    "El encabezado Idempotency-Key no debe exceder 115 caracteres.");
        }

        String identificador = request.identificador().trim();
        String calidad = request.calidad().trim().toUpperCase(Locale.ROOT);
        int diasRetraso = request.diasRetraso();
        String referenciaPrestamo = request.referenciaPrestamo().trim();

        String referenciaOrigen = PREFIJO_BIBLIOTECA + referenciaPrestamo;
        String claveIdempotencia = PREFIJO_BIBLIOTECA + claveLimpia;
        String huella = calcularHuella(identificador, calidad, diasRetraso, referenciaPrestamo);

        ResultadoRegistroMulta existente = buscarExistente(claveIdempotencia, referenciaOrigen, huella, referenciaPrestamo);
        if (existente != null) {
            return existente;
        }

        var persona = identificadorResolver.resolver(identificador);

        if (!persona.activo()) {
            throw CobroException.conflict(
                    "El titular se encuentra inactivo."
            );
        }

        if (persona.calidad() == null ||
                !calidad.equalsIgnoreCase(persona.calidad().trim())) {

            throw CobroException.invalid(
                    "calidad",
                    "La calidad enviada no coincide con la registrada en Colecturia."
            );
        }

        List<Map<String, Object>> aranceles = jdbc.queryForList("""
                SELECT id FROM arancel
                WHERE lower(btrim(nombre)) = lower(?) AND activo = TRUE
                ORDER BY id LIMIT 1
                """, NOMBRE_ARANCEL_MULTA);
        if (aranceles.isEmpty()) {
            throw CobroException.notFound("El arancel 'Multa de biblioteca' no esta registrado o no esta activo.");
        }
        UUID arancelId = extraerUuid(aranceles.get(0).get("id"));

        LocalDate hoy = LocalDate.now(ZONA);
        List<Map<String, Object>> tarifas = jdbc.queryForList("""
                SELECT id, monto FROM tarifa
                WHERE arancel_id = ?
                  AND vigente_desde <= ?
                  AND (vigente_hasta IS NULL OR vigente_hasta >= ?)
                  AND (UPPER(calidad) = ? OR calidad IS NULL)
                ORDER BY CASE WHEN calidad IS NOT NULL THEN 0 ELSE 1 END, vigente_desde DESC, id
                LIMIT 1
                """, arancelId, hoy, hoy, calidad);
        if (tarifas.isEmpty()) {
            throw CobroException.notFound("No existe una tarifa vigente de multa de biblioteca para la calidad: " + calidad);
        }
        UUID tarifaId = extraerUuid(tarifas.get(0).get("id"));
        BigDecimal tarifaMonto = extraerMonto(tarifas.get(0).get("monto"));
        BigDecimal montoTotal = tarifaMonto.multiply(BigDecimal.valueOf(diasRetraso)).setScale(2, RoundingMode.HALF_UP);

        if (montoTotal.signum() <= 0 ||
                montoTotal.compareTo(
                        new BigDecimal("99999999.99")) > 0) {

            throw CobroException.conflict(
                    "El monto calculado de la multa no es valido."
            );
        }

        UUID fineId = UUID.randomUUID();
        int insertados = jdbc.update("""
                INSERT INTO obligacion (
                    id, persona_id, arancel_id, tarifa_id, monto, estado,
                    fecha_emision, fecha_vencimiento, referencia_origen, unidades,
                    idempotency_key, huella_solicitud
                )
                VALUES (?, ?, ?, ?, ?, 'PENDIENTE', NOW(), ?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """,
                fineId, persona.id(), arancelId, tarifaId, montoTotal,
                hoy.plusDays(DIAS_VENCIMIENTO_MULTA), referenciaOrigen, diasRetraso,
                claveIdempotencia, huella);

        if (insertados == 1) {
            return new ResultadoRegistroMulta(new RegistroMultaResponse(fineId, montoTotal, "PENDIENTE"), false);
        }

        // Otra transaccion concurrente confirmo la misma clave o referencia de prestamo.
        ResultadoRegistroMulta concurrente = buscarExistente(claveIdempotencia, referenciaOrigen, huella, referenciaPrestamo);
        if (concurrente != null) {
            return concurrente;
        }
        throw CobroException.conflict("La solicitud entra en conflicto con una multa existente.");
    }

    private ResultadoRegistroMulta buscarExistente(String claveIdempotencia, String referenciaOrigen,
            String huella, String referenciaPrestamo) {
        List<Map<String, Object>> filas = jdbc.queryForList("""
                SELECT id, monto, estado, idempotency_key, huella_solicitud, referencia_origen
                FROM obligacion
                WHERE idempotency_key = ? OR referencia_origen = ?
                """, claveIdempotencia, referenciaOrigen);

        if (filas.isEmpty()) {
            return null;
        }

        for (Map<String, Object> fila : filas) {
            String keyGuardada = (String) fila.get("idempotency_key");
            if (claveIdempotencia.equals(keyGuardada)) {
                String huellaGuardada = (String) fila.get("huella_solicitud");
                if (!huella.equals(huellaGuardada)) {
                    throw CobroException.conflict("La clave Idempotency-Key ya fue utilizada con otros datos.");
                }
                return new ResultadoRegistroMulta(mapearRespuesta(fila), true);
            }
        }

        throw CobroException.conflict(
                "Ya existe una multa registrada para la referencia de prestamo: " + referenciaPrestamo);
    }

    private static RegistroMultaResponse mapearRespuesta(Map<String, Object> fila) {
        UUID id = extraerUuid(fila.get("id"));
        BigDecimal monto = extraerMonto(fila.get("monto"));
        String estado = fila.get("estado") == null ? "PENDIENTE" : fila.get("estado").toString();
        return new RegistroMultaResponse(id, monto, estado);
    }

    private static String calcularHuella(String identificador, String calidad, int diasRetraso,
            String referenciaPrestamo) {
        String contenido = String.join("|",
                identificador.toUpperCase(Locale.ROOT),
                calidad.toUpperCase(Locale.ROOT),
                Integer.toString(diasRetraso),
                referenciaPrestamo);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(contenido.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no esta disponible", ex);
        }
    }

    private static UUID extraerUuid(Object valor) {
        return valor instanceof UUID uuid ? uuid : UUID.fromString(valor.toString());
    }

    private static BigDecimal extraerMonto(Object valor) {
        BigDecimal numero = valor instanceof BigDecimal bd ? bd : new BigDecimal(valor.toString());
        return numero.setScale(2, RoundingMode.HALF_UP);
    }

    public record ResultadoRegistroMulta(RegistroMultaResponse multa, boolean repetida) {
    }
}
