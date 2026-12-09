package com.colecturia.backend.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

public class CobroException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final Map<String, String> details;

    private CobroException(HttpStatus status, String code, String message, Map<String, String> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = Map.copyOf(details);
    }

    public static CobroException invalid(String field, String message) {
        return new CobroException(HttpStatus.BAD_REQUEST, "ERR_REGLA_CAPTURA", message, Map.of(field, message));
    }

    public static CobroException notFound(String message) {
        return new CobroException(HttpStatus.NOT_FOUND, "ERR_RECURSO_NO_ENCONTRADO", message, Map.of());
    }

    public static CobroException conflict(String message) {
        return new CobroException(HttpStatus.CONFLICT, "ERR_CONFLICTO_ESTADO", message, Map.of());
    }

    public static CobroException invalidEntity(String message) {
        return new CobroException(HttpStatus.UNPROCESSABLE_ENTITY, "ERR_ENTIDAD_NO_VALIDA", message, Map.of());
    }

    public static CobroException unauthenticated() {
        return new CobroException(HttpStatus.UNAUTHORIZED, "ERR_AUTENTICACION_REQUERIDA",
                "Se requiere una sesion autenticada con el proveedor de identidad.", Map.of());
    }

    public static CobroException forbidden(String message) {
        return new CobroException(HttpStatus.FORBIDDEN, "ERR_ACCESO_DENEGADO", message, Map.of());
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
    public Map<String, String> getDetails() { return details; }
}
