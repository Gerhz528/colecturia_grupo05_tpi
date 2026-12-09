package com.colecturia.backend.repository;

import com.colecturia.backend.entity.DetalleCobro;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DetalleCobroRepository extends JpaRepository<DetalleCobro, UUID> {
}