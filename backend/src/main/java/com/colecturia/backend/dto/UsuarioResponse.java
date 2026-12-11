package com.colecturia.backend.dto;

import java.util.List;
import java.util.UUID;

public record UsuarioResponse(
    UUID id,
    String username,
    String email,
    Boolean activo,
    List<String> roles,    // <-- NUEVO
    UUID personaId         // <-- NUEVO (opcional, para saber su carnet)
) {}