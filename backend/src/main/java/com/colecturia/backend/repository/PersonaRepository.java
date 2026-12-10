package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Persona;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface PersonaRepository extends JpaRepository<Persona, UUID> {
    Optional<Persona> findByCarnet(String carnet);
    Optional<Persona> findByCarnetIgnoreCase(String carnet);
}
