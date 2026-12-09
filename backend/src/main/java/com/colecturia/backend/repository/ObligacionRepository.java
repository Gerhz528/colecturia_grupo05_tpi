package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Obligacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

public interface ObligacionRepository extends JpaRepository<Obligacion, UUID> {
    List<Obligacion> findByPersonaIdAndEstado(UUID personaId, String estado);

    @Query("SELECT o FROM Obligacion o WHERE o.persona.id = :personaId AND o.estado = 'PENDIENTE'")
    List<Obligacion> findPendientesByPersona(@Param("personaId") UUID personaId);

    // Orden estable para solicitudes que comparten varias obligaciones.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Obligacion o WHERE o.id IN :ids ORDER BY o.id")
    List<Obligacion> findAllForUpdate(@Param("ids") List<UUID> ids);
}
