package com.colecturia.backend.dto;

public record UsuarioRequest(
    String username,
    String email,
    Boolean activo
) {}