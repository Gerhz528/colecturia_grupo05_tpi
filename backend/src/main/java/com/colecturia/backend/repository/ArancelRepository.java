package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Arancel;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ArancelRepository extends JpaRepository<Arancel, UUID> {
}