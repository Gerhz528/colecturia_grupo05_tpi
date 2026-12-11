package com.colecturia.backend.service;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.dto.RegistroCobroResult;
import com.colecturia.backend.entity.*;
import com.colecturia.backend.repository.*;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.notificaciones.NotificacionCobroService;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.security.oauth2.jwt.Jwt;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.Map;

@Service
public class CobroService {
    private static final ZoneId ZONA =
            ZoneId.of("America/El_Salvador");
    private final PersonaRepository personaRepository;
    private final ObligacionRepository obligacionRepository;
    private final TurnoCajaRepository turnoCajaRepository;
    private final CobroRepository cobroRepository;
    private final DetalleCobroRepository detalleCobroRepository;
    private final Validator validator;
    private final AccesoCajaService acceso;
    private final IdempotenciaCobroService idempotencia;
    private final AuditoriaCajaService auditoria;
    private final NotificacionCobroService notificaciones;

    public CobroService(PersonaRepository personaRepository,
                        ObligacionRepository obligacionRepository,
                        TurnoCajaRepository turnoCajaRepository,
                        CobroRepository cobroRepository,
                        DetalleCobroRepository detalleCobroRepository,
                        Validator validator, AccesoCajaService acceso,
                        IdempotenciaCobroService idempotencia, AuditoriaCajaService auditoria,
                        NotificacionCobroService notificaciones) {
        this.personaRepository = personaRepository;
        this.obligacionRepository = obligacionRepository;
        this.turnoCajaRepository = turnoCajaRepository;
        this.cobroRepository = cobroRepository;
        this.detalleCobroRepository = detalleCobroRepository;
        this.validator = validator;
        this.acceso = acceso;
        this.idempotencia = idempotencia;
        this.auditoria = auditoria;
        this.notificaciones = notificaciones;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RegistroCobroResult registrarCobro(CobroRequest request, UUID clave, Jwt token) {
        validarSolicitud(request);
        UUID usuarioId = acceso.exigirColector(token);
        ComprobanteResponse anterior = idempotencia.recuperarOReservar(usuarioId, clave, request);
        if (anterior != null) {
            return new RegistroCobroResult(anterior, true);
        }
        // 1. Validar que el turno esté abierto
        TurnoCaja turno = turnoCajaRepository.findByIdForUpdate(request.getTurnoCajaId())
            .orElseThrow(() -> CobroException.notFound("Turno de caja no encontrado"));
        acceso.exigirPropietario(turno, usuarioId);
        TurnoCajaService.exigirAbierto(turno);

        // 2. Validar persona
        Persona persona = personaRepository.findById(request.getPersonaId())
            .orElseThrow(() -> CobroException.notFound("Persona no encontrada"));
        if (!Boolean.TRUE.equals(persona.getActivo())) {
            throw CobroException.invalidEntity("La persona debe estar activa para registrar un cobro");
        }

        // 4. Obtener obligaciones y validar que pertenezcan a la persona y estén pendientes
        List<Obligacion> obligaciones = obligacionRepository.findAllForUpdate(request.getObligacionesIds());
        if (obligaciones.size() != request.getObligacionesIds().size()) {
            throw CobroException.notFound("Alguna obligacion seleccionada no existe");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Obligacion o : obligaciones) {
            if (o.getPersona() == null || !persona.getId().equals(o.getPersona().getId())) {
                throw CobroException.invalidEntity("Todas las obligaciones deben pertenecer a la persona seleccionada");
            }
            if (!"PENDIENTE".equals(o.getEstado())) {
                throw CobroException.conflict("La obligacion " + o.getId() + " no esta pendiente");
            }
            if (o.getMonto() == null || o.getMonto().signum() <= 0
                    || o.getMonto().stripTrailingZeros().scale() > 2) {
                throw CobroException.invalidEntity("Las obligaciones deben tener un monto positivo con hasta dos decimales");
            }
            total = total.add(o.getMonto());
        }

        if (total.compareTo(request.getImporte()) != 0) {
            throw CobroException.invalid("importe", "El importe debe coincidir exactamente con el total de las obligaciones");
        }
        total = total.setScale(2, RoundingMode.UNNECESSARY);

        // 5. Crear el cobro
        Cobro cobro = new Cobro();
        cobro.setPersona(persona);
        cobro.setTurnoCaja(turno);
        cobro.setMedioPago(request.getMedioPago());
        cobro.setReferenciaPago(request.getReferenciaPago() == null || request.getReferenciaPago().isBlank()
                ? null : request.getReferenciaPago().trim());
        cobro.setTotal(total);
        cobro.setCodigoQr(UUID.randomUUID());
        cobro.setFechaCobro(LocalDateTime.now(ZONA));
        cobro = cobroRepository.save(cobro);

        // 6. Crear los detalles y actualizar obligaciones
        List<ComprobanteResponse.DetalleComprobante> detalleDtos = new ArrayList<>();
        for (Obligacion o : obligaciones) {
            DetalleCobro detalle = new DetalleCobro();
            detalle.setCobro(cobro);
            detalle.setObligacion(o);
            detalle.setMonto(o.getMonto());
            detalle.setVigente(true);
            detalleCobroRepository.save(detalle);

            o.setEstado("PAGADA");
            obligacionRepository.save(o);

            detalleDtos.add(new ComprobanteResponse.DetalleComprobante(
                o.getArancel().getNombre(), o.getMonto()));
        }

        // 7. Armar la respuesta
        ComprobanteResponse response = new ComprobanteResponse();
        response.setCobroId(cobro.getId());
        response.setCodigoQr(cobro.getCodigoQr());
        response.setCarnet(persona.getCarnet());
        response.setNombrePersona(persona.getNombre());
        response.setMedioPago(cobro.getMedioPago());
        response.setTotal(cobro.getTotal());
        response.setFechaCobro(cobro.getFechaCobro());
        response.setDetalles(detalleDtos);
        detalleCobroRepository.flush();
        auditoria.registrar(usuarioId, "REGISTRO_COBRO", "cobro", cobro.getId(),
                Map.of("turnoCajaId", turno.getId().toString(), "total", total,
                        "medioPago", cobro.getMedioPago()));
        idempotencia.completar(usuarioId, clave, response);
        notificaciones.encolar(persona.getId(), response);
        return new RegistroCobroResult(response, false);
    }

    @Transactional(readOnly = true)
    public ComprobanteResponse consultarComprobante(UUID cobroId) {
        Cobro cobro = cobroRepository.findById(cobroId)
            .orElseThrow(() -> CobroException.notFound("Comprobante no encontrado"));

        ComprobanteResponse response = new ComprobanteResponse();
        response.setCobroId(cobro.getId());
        response.setCodigoQr(cobro.getCodigoQr());
        response.setCarnet(cobro.getPersona().getCarnet());
        response.setNombrePersona(cobro.getPersona().getNombre());
        response.setMedioPago(cobro.getMedioPago());
        response.setTotal(cobro.getTotal());
        response.setFechaCobro(cobro.getFechaCobro());

        List<ComprobanteResponse.DetalleComprobante> detalles = cobro.getDetalles().stream()
            .map(d -> new ComprobanteResponse.DetalleComprobante(
                d.getObligacion().getArancel().getNombre(), d.getMonto()))
            .toList();
        response.setDetalles(detalles);
        return response;
    }


    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> anularCobro(
            UUID cobroId,
            String motivo,
            Jwt token) {

        // 1. Validar permisos
        UUID usuarioId = acceso.exigirColectorGeneral(token);

        if (motivo == null || motivo.isBlank()) {
            throw CobroException.invalid(
                    "motivo",
                    "El motivo de la anulación es obligatorio."
            );
        }

        String motivoLimpio = motivo.strip();

        if (motivoLimpio.length() > 500) {
            throw CobroException.invalid(
                    "motivo",
                    "El motivo no puede superar los 500 caracteres."
            );
        }

        // 2. Identificar y bloquear el turno
        UUID turnoId = cobroRepository.buscarTurnoId(cobroId)
                .orElseThrow(() ->
                        CobroException.notFound("Cobro no encontrado.")
                );

        TurnoCaja turno = turnoCajaRepository.findByIdForUpdate(turnoId)
                .orElseThrow(() ->
                        CobroException.notFound("Turno de caja no encontrado.")
                );

        TurnoCajaService.exigirAbierto(turno);

        // 3. Consultar y validar el cobro
        Cobro cobro = cobroRepository.findById(cobroId)
                .orElseThrow(() ->
                        CobroException.notFound("Cobro no encontrado.")
                );

        if (cobro.getAnulado() != null) {
            throw CobroException.conflict(
                    "El cobro ya se encuentra anulado."
            );
        }

        LocalDateTime ahora = LocalDateTime.now(ZONA)
                .truncatedTo(ChronoUnit.MICROS);

        if (cobro.getFechaCobro() == null
                || !cobro.getFechaCobro().toLocalDate()
                .equals(ahora.toLocalDate())) {

            throw CobroException.conflict(
                    "Solo se pueden anular cobros realizados el mismo día."
            );
        }

        // 4. Bloquear las obligaciones relacionadas
        List<UUID> obligacionesIds =
                cobroRepository.buscarObligacionesIds(cobroId);

        if (obligacionesIds.isEmpty()) {
            throw CobroException.conflict(
                    "El cobro no tiene obligaciones asociadas."
            );
        }

        List<Obligacion> obligaciones =
                obligacionRepository.findAllForUpdate(obligacionesIds);

        if (obligaciones.size() != obligacionesIds.size()) {
            throw CobroException.conflict(
                    "No se encontraron todas las obligaciones del cobro."
            );
        }

        for (Obligacion obligacion : obligaciones) {

            if (!"PAGADA".equals(obligacion.getEstado())) {
                throw CobroException.conflict(
                        "Una de las obligaciones no se encuentra pagada."
                );
            }
        }

        List<DetalleCobro> detalles = cobro.getDetalles();

        for (DetalleCobro detalle : detalles) {

            if (!Boolean.TRUE.equals(detalle.getVigente())) {
                throw CobroException.conflict(
                        "El cobro contiene detalles que ya no están vigentes."
                );
            }
        }

        // 5. Invalidar los detalles
        for (DetalleCobro detalle : detalles) {
            detalle.setVigente(false);
        }

        detalleCobroRepository.saveAll(detalles);

        // 6. Restablecer las obligaciones
        for (Obligacion obligacion : obligaciones) {
            obligacion.setEstado("PENDIENTE");
        }

        obligacionRepository.saveAll(obligaciones);

        // 7. Marcar el cobro como anulado
        cobro.setAnulado(ahora);
        cobroRepository.saveAndFlush(cobro);

        // 8. Registrar auditoría
        auditoria.registrar(
                usuarioId,
                "ANULACION_COBRO",
                "cobro",
                cobroId,
                Map.of(
                        "motivo", motivoLimpio,
                        "turnoCajaId", turnoId.toString(),
                        "total", cobro.getTotal(),
                        "medioPago", cobro.getMedioPago(),
                        "obligacionesRestablecidas", obligaciones.size()
                )
        );

        // 9. Responder
        return Map.of(
                "cobroId", cobroId,
                "codigoQr", cobro.getCodigoQr(),
                "estado", "ANULADO",
                "anulado", ahora,
                "montoAnulado", cobro.getTotal(),
                "motivo", motivoLimpio,
                "obligacionesRestablecidas", obligaciones.size()
        );
    }



    private void validarSolicitud(CobroRequest request) {
        if (request == null) {
            throw CobroException.invalid("solicitud", "El cuerpo del cobro es obligatorio");
        }
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
        if (new HashSet<>(request.getObligacionesIds()).size() != request.getObligacionesIds().size()) {
            throw CobroException.invalid("obligacionesIds", "No se permite repetir obligaciones en un cobro");
        }
        if (("CHEQUE".equals(request.getMedioPago()) || "TARJETA".equals(request.getMedioPago()))
                && (request.getReferenciaPago() == null || request.getReferenciaPago().isBlank())) {
            throw CobroException.invalid("referenciaPago", "La referencia es obligatoria para cheque o tarjeta");
        }
    }
}
