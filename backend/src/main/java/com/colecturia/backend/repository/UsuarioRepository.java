package com.colecturia.backend.repository;

import com.colecturia.backend.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    
    @Query(value = "SELECT r.nombre FROM rol r JOIN usuario_rol ur ON r.id = ur.rol_id WHERE ur.usuario_id = :usuarioId", nativeQuery = true)
    List<String> findRolesByUsuarioId(@Param("usuarioId") UUID usuarioId);
    
    @Query(value = "SELECT COUNT(*) FROM usuario u JOIN usuario_rol ur ON u.id = ur.usuario_id JOIN rol r ON r.id = ur.rol_id WHERE r.nombre = :rol", nativeQuery = true)
    long countByRolNombre(@Param("rol") String rol);
}