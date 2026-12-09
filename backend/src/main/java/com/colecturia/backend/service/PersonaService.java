package com.colecturia.backend.service;

import com.colecturia.backend.entity.Persona;
import com.colecturia.backend.repository.PersonaRepository;
import org.springframework.stereotype.Service;
import java.util.Optional;
import java.util.UUID;

@Service
public class PersonaService {
    private final PersonaRepository personaRepository;

    public PersonaService(PersonaRepository personaRepository) {
        this.personaRepository = personaRepository;
    }

    public Optional<Persona> buscarPorId(UUID id) {
        return personaRepository.findById(id);
    }

    public Optional<Persona> buscarPorCarnet(String carnet) {
        return personaRepository.findByCarnet(carnet);
    }
}