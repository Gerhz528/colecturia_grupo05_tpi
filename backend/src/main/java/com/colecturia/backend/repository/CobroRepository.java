package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Cobro;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface CobroRepository extends JpaRepository<Cobro, UUID> {
    Optional<Cobro> findByCodigoQr(UUID codigoQr);
}