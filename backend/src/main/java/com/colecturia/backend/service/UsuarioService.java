package com.colecturia.backend.service;

import com.colecturia.backend.dto.UsuarioRequest;
import com.colecturia.backend.dto.UsuarioResponse;
import com.colecturia.backend.entity.Usuario;
import com.colecturia.backend.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;

    public UsuarioService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    // 1. Listar todos los usuarios
    public List<UsuarioResponse> listar() {
        return usuarioRepository.findAll().stream()
            .map(u -> new UsuarioResponse(u.getId(), u.getUsername(), u.getEmail(), u.getActivo()))
            .collect(Collectors.toList());
    }

    // 2. Actualizar un usuario (Para cambiar estado activo/inactivo o email)
    public UsuarioResponse actualizar(UUID id, UsuarioRequest request) {
        Usuario usuario = usuarioRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
        
        usuario.setUsername(request.username());
        usuario.setEmail(request.email());
        if (request.activo() != null) {
            usuario.setActivo(request.activo());
        }
        
        usuario = usuarioRepository.save(usuario);
        return new UsuarioResponse(usuario.getId(), usuario.getUsername(), usuario.getEmail(), usuario.getActivo());
    }

    // 3. Crear un usuario (Para el formulario de "Registrar Nuevo Usuario")
    public UsuarioResponse crear(UsuarioRequest request) {
        Usuario usuario = new Usuario();
        usuario.setUsername(request.username());
        usuario.setEmail(request.email());
        usuario.setActivo(request.activo() != null ? request.activo() : true);
        // Nota: Por ahora no guardamos contraseña porque el login es con Keycloak
        usuario = usuarioRepository.save(usuario);
        return new UsuarioResponse(usuario.getId(), usuario.getUsername(), usuario.getEmail(), usuario.getActivo());
    }

    // 4. Obtener estadísticas (Para el Panel de Administración)
    public Map<String, Object> obtenerEstadisticas() {
        long total = usuarioRepository.count();
        
        long colectores = usuarioRepository.countByRolNombre("COLECTOR");
        long colectoresGenerales = usuarioRepository.countByRolNombre("COLECTOR_GENERAL");
        long admins = usuarioRepository.countByRolNombre("ADMIN_TECNICO");
        
        return Map.of(
            "totalUsuarios", total,
            "distribucionRoles", Map.of(
                "COLECTOR", colectores,
                "COLECTOR_GENERAL", colectoresGenerales,
                "ADMIN_TECNICO", admins
            )
        );
    }
}