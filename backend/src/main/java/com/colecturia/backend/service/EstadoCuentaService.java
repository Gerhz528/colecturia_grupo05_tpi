package com.colecturia.backend.service;

import com.colecturia.backend.dto.EstadoCuentaResponse;
import com.colecturia.backend.dto.ObligacionDto;
import com.colecturia.backend.entity.Obligacion;
import com.colecturia.backend.entity.Persona;
import com.colecturia.backend.repository.ObligacionRepository;
import com.colecturia.backend.repository.PersonaRepository;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class EstadoCuentaService {
    private final PersonaRepository personaRepository;
    private final ObligacionRepository obligacionRepository;

    public EstadoCuentaService(PersonaRepository personaRepository,
                               ObligacionRepository obligacionRepository) {
        this.personaRepository = personaRepository;
        this.obligacionRepository = obligacionRepository;
    }

    public EstadoCuentaResponse consultarEstadoCuenta(UUID personaId) {
        Persona persona = personaRepository.findById(personaId)
            .orElseThrow(() -> new RuntimeException("Persona no encontrada"));

        List<Obligacion> pendientes = obligacionRepository.findPendientesByPersona(personaId);

        List<ObligacionDto> dtos = pendientes.stream().map(o -> {
            ObligacionDto dto = new ObligacionDto();
            dto.setId(o.getId());
            dto.setArancel(o.getArancel().getNombre());
            dto.setMonto(o.getMonto());
            dto.setFechaVencimiento(o.getFechaVencimiento());
            dto.setEstado(o.getEstado());
            return dto;
        }).collect(Collectors.toList());

        BigDecimal total = pendientes.stream()
            .map(Obligacion::getMonto)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        EstadoCuentaResponse response = new EstadoCuentaResponse();
        response.setPersonaId(persona.getId());
        response.setCarnet(persona.getCarnet());
        response.setNombre(persona.getNombre());
        response.setCalidad(persona.getCalidad());
        response.setObligacionesPendientes(dtos);
        response.setTotalDeuda(total);
        response.setSolvente(pendientes.isEmpty());
        return response;
    }
}