package com.colecturia.backend.dto;

import java.util.UUID;

public record UsuarioResponse(
    UUID id,
    String username,
    String email,
    Boolean activo
) {}