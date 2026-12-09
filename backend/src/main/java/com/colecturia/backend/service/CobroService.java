package com.colecturia.backend.service;

import com.colecturia.backend.dto.CobroRequest;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.entity.*;
import com.colecturia.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CobroService {
    private final PersonaRepository personaRepository;
    private final ObligacionRepository obligacionRepository;
    private final TurnoCajaRepository turnoCajaRepository;
    private final CobroRepository cobroRepository;
    private final DetalleCobroRepository detalleCobroRepository;

    public CobroService(PersonaRepository personaRepository,
                        ObligacionRepository obligacionRepository,
                        TurnoCajaRepository turnoCajaRepository,
                        CobroRepository cobroRepository,
                        DetalleCobroRepository detalleCobroRepository) {
        this.personaRepository = personaRepository;
        this.obligacionRepository = obligacionRepository;
        this.turnoCajaRepository = turnoCajaRepository;
        this.cobroRepository = cobroRepository;
        this.detalleCobroRepository = detalleCobroRepository;
    }

    @Transactional
    public ComprobanteResponse registrarCobro(CobroRequest request) {
        // 1. Validar que el turno esté abierto
        TurnoCaja turno = turnoCajaRepository.findById(request.getTurnoCajaId())
            .orElseThrow(() -> new RuntimeException("Turno de caja no encontrado"));
        if (!"ABIERTO".equals(turno.getEstado())) {
            throw new RuntimeException("El turno de caja no está abierto");
        }

        // 2. Validar persona
        Persona persona = personaRepository.findById(request.getPersonaId())
            .orElseThrow(() -> new RuntimeException("Persona no encontrada"));

        // 3. Validar medio de pago y referencia
        if (("CHEQUE".equals(request.getMedioPago()) || "TARJETA".equals(request.getMedioPago()))
            && (request.getReferenciaPago() == null || request.getReferenciaPago().isBlank())) {
            throw new RuntimeException("La referencia de pago es obligatoria para cheque o tarjeta");
        }

        // 4. Obtener obligaciones y validar que pertenezcan a la persona y estén pendientes
        List<Obligacion> obligaciones = obligacionRepository.findAllById(request.getObligacionesIds());
        if (obligaciones.size() != request.getObligacionesIds().size()) {
            throw new RuntimeException("Alguna obligación no existe");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Obligacion o : obligaciones) {
            if (!o.getPersona().getId().equals(persona.getId())) {
                throw new RuntimeException("La obligación no pertenece a la persona");
            }
            if (!"PENDIENTE".equals(o.getEstado())) {
                throw new RuntimeException("La obligación " + o.getId() + " no está pendiente");
            }
            total = total.add(o.getMonto());
        }

        // 5. Crear el cobro
        Cobro cobro = new Cobro();
        cobro.setPersona(persona);
        cobro.setTurnoCaja(turno);
        cobro.setMedioPago(request.getMedioPago());
        cobro.setReferenciaPago(request.getReferenciaPago());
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
        return response;
    }

    public ComprobanteResponse consultarComprobante(UUID cobroId) {
        Cobro cobro = cobroRepository.findById(cobroId)
            .orElseThrow(() -> new RuntimeException("Comprobante no encontrado"));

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
}