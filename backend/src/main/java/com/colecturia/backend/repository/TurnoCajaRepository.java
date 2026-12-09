package com.colecturia.backend.repository;

import com.colecturia.backend.entity.TurnoCaja;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TurnoCajaRepository extends JpaRepository<TurnoCaja, UUID> {
    Optional<TurnoCaja> findByCajaAndFechaAndEstado(String caja, LocalDate fecha, String estado);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TurnoCaja t WHERE t.id = :id")
    Optional<TurnoCaja> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT t FROM TurnoCaja t WHERE upper(trim(t.caja)) = :caja AND t.estado = 'ABIERTO'")
    Optional<TurnoCaja> findAbiertoPorCaja(@Param("caja") String caja);

    @Query("SELECT count(t) > 0 FROM TurnoCaja t WHERE upper(trim(t.caja)) = :caja AND t.fecha = :fecha")
    boolean existeEnFecha(@Param("caja") String caja, @Param("fecha") LocalDate fecha);
}
