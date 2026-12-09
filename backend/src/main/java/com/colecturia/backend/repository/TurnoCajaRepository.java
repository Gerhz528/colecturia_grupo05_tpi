package com.colecturia.backend.repository;

import com.colecturia.backend.entity.TurnoCaja;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface TurnoCajaRepository extends JpaRepository<TurnoCaja, UUID> {
    Optional<TurnoCaja> findByCajaAndFechaAndEstado(String caja, LocalDate fecha, String estado);
}