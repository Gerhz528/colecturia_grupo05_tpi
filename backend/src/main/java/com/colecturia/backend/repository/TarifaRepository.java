package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Tarifa;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface TarifaRepository extends JpaRepository<Tarifa, UUID> {
    Optional<Tarifa> findFirstByArancelIdAndCalidadAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(
        UUID arancelId, String calidad, LocalDate hoy);
}