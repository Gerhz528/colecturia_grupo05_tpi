package com.colecturia.backend.repository;

import com.colecturia.backend.entity.CicloAcademico;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface CicloAcademicoRepository extends JpaRepository<CicloAcademico, UUID> {
}