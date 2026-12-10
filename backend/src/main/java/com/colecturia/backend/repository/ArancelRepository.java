package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Arancel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.UUID;

public interface ArancelRepository extends JpaRepository<Arancel, UUID> {
    Page<Arancel> findByNombreContainingIgnoreCase(String nombre, Pageable pageable);
    Page<Arancel> findByNombreContainingIgnoreCaseAndActivo(String nombre, Boolean activo, Pageable pageable);
}
