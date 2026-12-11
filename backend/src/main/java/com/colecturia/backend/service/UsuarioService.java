package com.colecturia.backend.service;

import com.colecturia.backend.dto.UsuarioRequest;
import com.colecturia.backend.dto.UsuarioResponse;
import com.colecturia.backend.entity.Usuario;
import com.colecturia.backend.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    // Método auxiliar para obtener los roles
    private List<String> obtenerRoles(UUID usuarioId) {
        return usuarioRepository.findRolesByUsuarioId(usuarioId);
    }

    // 1. Listar todos los usuarios
    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return usuarioRepository.findAll().stream()
                .map(u -> new UsuarioResponse(
                        u.getId(),
                        u.getUsername(),
                        u.getEmail(),
                        u.getActivo(),
                        obtenerRoles(u.getId()),   // <-- Roles reales
                        u.getPersonaId()           // <-- Persona ID
                ))
                .collect(Collectors.toList());
    }

    // 2. Actualizar un usuario
    @Transactional
    public UsuarioResponse actualizar(UUID id, UsuarioRequest request) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

        usuario.setUsername(request.username());
        usuario.setEmail(request.email());
        if (request.activo() != null) {
            usuario.setActivo(request.activo());
        }

        usuario = usuarioRepository.save(usuario);
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getEmail(),
                usuario.getActivo(),
                obtenerRoles(usuario.getId()),
                usuario.getPersonaId()
        );
    }

    // 3. Crear un usuario
    @Transactional
    public UsuarioResponse crear(UsuarioRequest request) {
        Usuario usuario = new Usuario();
        usuario.setUsername(request.username());
        usuario.setEmail(request.email());
        usuario.setActivo(request.activo() != null ? request.activo() : true);
        usuario = usuarioRepository.save(usuario);
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getEmail(),
                usuario.getActivo(),
                obtenerRoles(usuario.getId()),
                usuario.getPersonaId()
        );
    }

    // 4. Obtener estadísticas
    @Transactional(readOnly = true)
    public Map<String, Object> obtenerEstadisticas() {
        long total = usuarioRepository.count();

        long colectores = usuarioRepository.countByRolNombre("COLECTOR");
        long colectoresGenerales = usuarioRepository.countByRolNombre("COLECTOR_GENERAL");
        long admins = usuarioRepository.countByRolNombre("ADMIN_LOCAL");
        long estudiantes = usuarioRepository.countByRolNombre("ESTUDIANTE");
        long docentes = usuarioRepository.countByRolNombre("DOCENTE");

        return Map.of(
                "totalUsuarios", total,
                "distribucionRoles", Map.of(
                        "COLECTOR", colectores,
                        "COLECTOR_GENERAL", colectoresGenerales,
                        "ADMIN_LOCAL", admins,
                        "ESTUDIANTE", estudiantes,
                        "DOCENTE", docentes
                )
        );
    }
}