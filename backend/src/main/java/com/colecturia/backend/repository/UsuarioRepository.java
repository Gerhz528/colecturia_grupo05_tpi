package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    
    @Query(value = "SELECT COUNT(*) FROM usuario u JOIN usuario_rol ur ON u.id = ur.usuario_id JOIN rol r ON r.id = ur.rol_id WHERE r.nombre = :rol", nativeQuery = true)
    long countByRolNombre(@Param("rol") String rol);
}