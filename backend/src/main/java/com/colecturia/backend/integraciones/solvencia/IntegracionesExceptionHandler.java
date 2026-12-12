package com.colecturia.backend.integraciones.solvencia;

import com.colecturia.backend.exception.CobroException;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.colecturia.backend.integraciones")
public class IntegracionesExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(CobroException.class)
    public ResponseEntity<Object> handleCobro(CobroException exception, WebRequest request) {
        return error(exception.getStatus(), exception.getCode(), exception.getMessage(),
                exception.getDetails(), new HttpHeaders(), request);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<Object> handleMissingHeader(MissingRequestHeaderException exception, WebRequest request) {
        return error(HttpStatus.BAD_REQUEST, "ERR_REGLA_CAPTURA",
                "Falta el encabezado obligatorio: " + exception.getHeaderName() + ".",
                Map.of(exception.getHeaderName(), "Encabezado obligatorio"), new HttpHeaders(), request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraints(ConstraintViolationException exception, WebRequest request) {
        Map<String, String> details = new TreeMap<>();
        exception.getConstraintViolations().forEach(violation ->
                details.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));
        return error(HttpStatus.BAD_REQUEST, "ERR_SOLICITUD_INVALIDA",
                "Revisa los campos de la solicitud.", details, new HttpHeaders(), request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> details = new TreeMap<>();
        exception.getBindingResult().getFieldErrors().forEach(field ->
                details.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return error(status, "ERR_SOLICITUD_INVALIDA",
                "Revisa los campos de la solicitud.", details, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return error(status, "ERR_SOLICITUD_INVALIDA",
                "El cuerpo JSON no es valido.", Map.of(), headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return error(status, "ERR_SOLICITUD_INVALIDA",
                "Uno de los parametros de la solicitud no es valido.", Map.of(), headers, request);
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ConcurrencyFailureException.class})
    public ResponseEntity<Object> handleConflict(Exception exception, WebRequest request) {
        return error(HttpStatus.CONFLICT, "ERR_CONFLICTO_ESTADO",
                "La operacion entra en conflicto con un registro existente.", Map.of(), new HttpHeaders(), request);
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class,
            QueryTimeoutException.class, DataAccessException.class})
    public ResponseEntity<Object> handleDatabaseFailure(Exception exception, WebRequest request) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "ERR_BD_NO_DISPONIBLE",
                "No fue posible consultar la base de datos.", Map.of(), new HttpHeaders(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception exception, WebRequest request) {
        logger.error("Error inesperado en integraciones", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_INTERNO",
                "Error interno del servidor.", Map.of(), new HttpHeaders(), request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean serverError = status.is5xxServerError();
        return error(status, serverError ? "ERR_INTERNO" : "ERR_SOLICITUD_INVALIDA",
                serverError ? "Error interno del servidor." : "La solicitud no es valida para esta operacion.",
                Map.of(), headers, request);
    }

    private ResponseEntity<Object> error(HttpStatusCode status, String code, String message,
            Map<String, String> details, HttpHeaders headers, WebRequest request) {
        String path = request instanceof ServletWebRequest servlet
                ? servlet.getRequest().getRequestURI() : "";
        return ResponseEntity.status(status).headers(headers).contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new IntegracionError(code, message, path, Instant.now().toString(), details));
    }

    public record IntegracionError(String error_code, String message, String path, String timestamp,
            Map<String, String> details) {
    }
}
