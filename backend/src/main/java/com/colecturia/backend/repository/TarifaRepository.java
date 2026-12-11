package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Tarifa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface TarifaRepository extends JpaRepository<Tarifa, UUID> {
    Page<Tarifa> findByArancelId(UUID arancelId, Pageable pageable);
    Optional<Tarifa> findFirstByArancelIdAndCalidadAndVigenteDesdeLessThanEqualOrderByVigenteDesdeDesc(
        UUID arancelId, String calidad, LocalDate hoy);
    Optional<Tarifa> findFirstByArancelIdAndCalidadOrderByVigenteDesdeDesc(
            UUID arancelId,
            String calidad
    );
}
