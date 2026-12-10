package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Arancel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArancelRepository extends JpaRepository<Arancel, UUID> {
    Page<Arancel> findByNombreContainingIgnoreCase(String nombre, Pageable pageable);
    Page<Arancel> findByNombreContainingIgnoreCaseAndActivo(String nombre, Boolean activo, Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Arancel a where a.id = :id")
    Optional<Arancel> buscarParaActualizar(@Param("id") UUID id);
}
