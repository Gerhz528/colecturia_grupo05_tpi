package com.colecturia.backend.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class ApiSecurityErrors {

    private final ObjectMapper objectMapper;

    public ApiSecurityErrors(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void unauthorized(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException exception) throws IOException {
        if (exception instanceof AuthenticationServiceException) {
            write(request, response, 503, "ERR_DEPENDENCIA_EXTERNA",
                    "No se pudo validar el token con el proveedor de identidad.");
        } else if (exception instanceof OAuth2AuthenticationException oauthException
                && OAuth2ErrorCodes.INVALID_REQUEST.equals(oauthException.getError().getErrorCode())) {
            write(request, response, 400, "ERR_SOLICITUD_INVALIDA",
                    "La cabecera de autenticacion no es valida.");
        } else {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            write(request, response, 401, "ERR_NO_AUTENTICADO",
                    "Se requiere un token de acceso valido y vigente.");
        }
    }

    public void forbidden(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException exception) throws IOException {
        write(request, response, 403, "ERR_ACCESO_DENEGADO",
                "El usuario no tiene permiso para realizar esta operacion.");
    }

    private void write(HttpServletRequest request, HttpServletResponse response,
            int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        objectMapper.writeValue(response.getOutputStream(),
                new ErrorResponse(code, message, request.getRequestURI(), Instant.now().toString()));
    }

    public record ErrorResponse(String error_code, String message, String path, String timestamp) {
    }
}
