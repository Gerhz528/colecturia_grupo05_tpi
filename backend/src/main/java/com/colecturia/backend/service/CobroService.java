package com.colecturia.backend.service;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.dto.RegistroCobroResult;
import com.colecturia.backend.entity.*;
import com.colecturia.backend.repository.*;
import com.colecturia.backend.exception.CobroException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.security.oauth2.jwt.Jwt;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.Map;

@Service
public class CobroService {
    private final PersonaRepository personaRepository;
    private final ObligacionRepository obligacionRepository;
    private final TurnoCajaRepository turnoCajaRepository;
    private final CobroRepository cobroRepository;
    private final DetalleCobroRepository detalleCobroRepository;
    private final Validator validator;
    private final AccesoCajaService acceso;
    private final IdempotenciaCobroService idempotencia;
    private final AuditoriaCajaService auditoria;

    public CobroService(PersonaRepository personaRepository,
                        ObligacionRepository obligacionRepository,
                        TurnoCajaRepository turnoCajaRepository,
                        CobroRepository cobroRepository,
                        DetalleCobroRepository detalleCobroRepository,
                        Validator validator, AccesoCajaService acceso,
                        IdempotenciaCobroService idempotencia, AuditoriaCajaService auditoria) {
        this.personaRepository = personaRepository;
        this.obligacionRepository = obligacionRepository;
        this.turnoCajaRepository = turnoCajaRepository;
        this.cobroRepository = cobroRepository;
        this.detalleCobroRepository = detalleCobroRepository;
        this.validator = validator;
        this.acceso = acceso;
        this.idempotencia = idempotencia;
        this.auditoria = auditoria;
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
