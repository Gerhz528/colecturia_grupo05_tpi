package com.colecturia.backend.service;

import com.colecturia.backend.dto.AperturaTurnoRequest;
import com.colecturia.backend.dto.CierreTurnoRequest;
import com.colecturia.backend.dto.TurnoCajaResponse;
import com.colecturia.backend.entity.TurnoCaja;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.repository.TurnoCajaRepository;
import com.colecturia.backend.repository.UsuarioRepository;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TurnoCajaService {
    private static final ZoneId ZONA = ZoneId.of("America/El_Salvador");
    private final TurnoCajaRepository turnos;
    private final UsuarioRepository usuarios;
    private final AccesoCajaService acceso;
    private final AuditoriaCajaService auditoria;
    private final JdbcTemplate jdbc;
    private final Validator validator;

    public TurnoCajaService(TurnoCajaRepository turnos, UsuarioRepository usuarios, AccesoCajaService acceso,
            AuditoriaCajaService auditoria, JdbcTemplate jdbc, Validator validator) {
        this.turnos = turnos;
        this.usuarios = usuarios;
        this.acceso = acceso;
        this.auditoria = auditoria;
        this.jdbc = jdbc;
        this.validator = validator;
    }

    @Transactional
    public TurnoCajaResponse abrir(AperturaTurnoRequest request, Jwt token) {
        validar(request);
        UUID usuarioId = acceso.exigirColector(token);
        String caja = normalizarCaja(request.caja());
        LocalDate fecha = LocalDate.now(ZONA);
        if (turnos.findAbiertoPorCaja(caja).isPresent()) {
            throw CobroException.conflict("La caja ya tiene un turno abierto.");
        }
        if (turnos.existeEnFecha(caja, fecha)) {
            throw CobroException.conflict("La caja ya tiene un turno registrado para esta fecha.");
        }
        TurnoCaja turno = new TurnoCaja();
        turno.setCaja(caja);
        turno.setFecha(fecha);
        turno.setAbiertoPor(usuarios.getReferenceById(usuarioId));
        // Los indices unicos resuelven tambien aperturas concurrentes de una caja sin filas previas.
        turnos.saveAndFlush(turno);
        auditoria.registrar(usuarioId, "APERTURA_CAJA", "turno_caja", turno.getId(),
                Map.of("caja", caja, "fecha", fecha.toString()));
        return respuesta(turno);
    }

    @Transactional(readOnly = true)
    public TurnoCajaResponse consultarActual(String caja, Jwt token) {
        UUID usuarioId = acceso.exigirColector(token);
        TurnoCaja turno = turnos.findAbiertoPorCaja(normalizarCaja(caja))
                .orElseThrow(() -> CobroException.notFound("La caja no tiene un turno abierto."));
        acceso.exigirPropietario(turno, usuarioId);
        return respuesta(turno);
    }

    @Transactional(readOnly = true)
    public TurnoCajaResponse consultar(UUID turnoId, Jwt token) {
        UUID usuarioId = acceso.exigirColector(token);
        TurnoCaja turno = turnos.findById(turnoId)
                .orElseThrow(() -> CobroException.notFound("Turno de caja no encontrado"));
        acceso.exigirPropietario(turno, usuarioId);
        return respuesta(turno);
    }

    @Transactional
    public TurnoCajaResponse cerrar(UUID turnoId, CierreTurnoRequest request, Jwt token) {
        validar(request);
        UUID usuarioId = acceso.exigirColector(token);
        // Mismo bloqueo que registrarCobro: los pagos anteriores terminan antes de calcular el arqueo.
        TurnoCaja turno = turnos.findByIdForUpdate(turnoId)
                .orElseThrow(() -> CobroException.notFound("Turno de caja no encontrado"));
        acceso.exigirPropietario(turno, usuarioId);
        exigirAbierto(turno);
        TurnoCajaResponse resumen = respuesta(turno);
        BigDecimal contado = request.efectivoContado().setScale(2);
        BigDecimal diferencia = contado.subtract(resumen.totalEfectivo());
        String observacion = request.observacion() == null ? null : request.observacion().trim();
        if (diferencia.signum() != 0 && (observacion == null || observacion.isEmpty())) {
            throw CobroException.invalid("observacion", "Debes explicar la diferencia de efectivo para cerrar la caja.");
        }
        turno.setEfectivoContado(contado);
        turno.setObservacionCierre(observacion == null || observacion.isEmpty() ? null : observacion);
        turno.setEstado("CERRADO");
        turno.setCerradoEn(LocalDateTime.now(ZONA).truncatedTo(ChronoUnit.MICROS));
        turnos.saveAndFlush(turno);
        auditoria.registrar(usuarioId, "CIERRE_CAJA", "turno_caja", turno.getId(), Map.of(
                "totalEfectivo", resumen.totalEfectivo(), "totalCheque", resumen.totalCheque(),
                "totalTarjeta", resumen.totalTarjeta(), "totalCobrado", resumen.totalCobrado(),
                "efectivoContado", contado, "diferenciaEfectivo", diferencia,
                "observacion", observacion == null ? "" : observacion));
        return respuesta(turno);
    }

    static void exigirAbierto(TurnoCaja turno) {
        if (!"ABIERTO".equals(turno.getEstado()) || turno.getCerradoEn() != null) {
            throw CobroException.conflict("El turno de caja no esta abierto");
        }
    }

    private TurnoCajaResponse respuesta(TurnoCaja turno) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(total) FILTER (WHERE medio_pago = 'EFECTIVO'), 0) AS efectivo,
                       COALESCE(SUM(total) FILTER (WHERE medio_pago = 'CHEQUE'), 0) AS cheque,
                       COALESCE(SUM(total) FILTER (WHERE medio_pago = 'TARJETA'), 0) AS tarjeta,
                       COALESCE(SUM(total), 0) AS total
                FROM cobro 
                WHERE turno_caja_id = ? 
                AND anulado IS NULL
                """, (rs, row) -> {
            BigDecimal efectivo = rs.getBigDecimal("efectivo").setScale(2);
            BigDecimal contado = turno.getEfectivoContado();
            return new TurnoCajaResponse(turno.getId(), turno.getCaja(), turno.getFecha(), turno.getEstado(),
                    turno.getAbiertoPor() == null ? null : turno.getAbiertoPor().getId(), turno.getCerradoEn(),
                    efectivo, rs.getBigDecimal("cheque").setScale(2), rs.getBigDecimal("tarjeta").setScale(2),
                    rs.getBigDecimal("total").setScale(2), contado,
                    contado == null ? null : contado.subtract(efectivo), turno.getObservacionCierre());
        }, turno.getId());
    }

    private String normalizarCaja(String caja) {
        if (caja == null || caja.isBlank() || caja.length() > 20) {
            throw CobroException.invalid("caja", "Indica una caja de hasta 20 caracteres.");
        }
        return caja.trim().toUpperCase(Locale.ROOT);
    }

    private void validar(Object request) {
        if (request == null) {
            throw CobroException.invalid("solicitud", "El cuerpo de la solicitud es obligatorio.");
        }
        var errores = validator.validate(request);
        if (!errores.isEmpty()) {
            throw new ConstraintViolationException(errores);
        }
    }
}
