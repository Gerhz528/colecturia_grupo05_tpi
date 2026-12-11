package com.colecturia.backend.notificaciones;

import java.util.UUID;

/** Instantanea persistida: los reintentos no reconstruyen ni cambian el mensaje. */
public record AvisoPendiente(UUID id, UUID reservaId, String origen, String asunto,
        String cuerpo, String destinatario, String clave, int intentos) {}
