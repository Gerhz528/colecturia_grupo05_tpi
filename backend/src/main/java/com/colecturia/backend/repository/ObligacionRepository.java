package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Obligacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface ObligacionRepository extends JpaRepository<Obligacion, UUID> {
    List<Obligacion> findByPersonaIdAndEstado(UUID personaId, String estado);

    @Query("SELECT o FROM Obligacion o WHERE o.persona.id = :personaId AND o.estado = 'PENDIENTE'")
    List<Obligacion> findPendientesByPersona(@Param("personaId") UUID personaId);
}