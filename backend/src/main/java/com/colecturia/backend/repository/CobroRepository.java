package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Cobro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.Optional;
import java.util.UUID;

public interface CobroRepository extends JpaRepository<Cobro, UUID> {
    Optional<Cobro> findByCodigoQr(UUID codigoQr);
    @EntityGraph(attributePaths = "persona")
    Page<Cobro> findByPersonaId(UUID personaId, Pageable pageable);
    @EntityGraph(attributePaths = "persona")
    Page<Cobro> findByPersonaCarnetIgnoreCase(String carnet, Pageable pageable);
}
