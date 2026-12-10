package com.colecturia.backend.exception;

import com.colecturia.backend.controller.CobroController;
import com.colecturia.backend.controller.TurnoCajaController;
import com.colecturia.backend.controller.VerificacionQrController;
import com.colecturia.backend.controller.EstadoCuentaController;
import com.colecturia.backend.controller.SolvenciaController;
import com.colecturia.backend.controller.OperadorLocalController;
import com.colecturia.backend.controller.CatalogoConsultaController;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import com.colecturia.backend.controller.CatalogoAdministracionController;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {CobroController.class, TurnoCajaController.class, VerificacionQrController.class,
        EstadoCuentaController.class, SolvenciaController.class, OperadorLocalController.class,
        CatalogoConsultaController.class, CatalogoAdministracionController.class})
public class CobroExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(CobroException.class)
    public ResponseEntity<Object> handleCobro(CobroException exception, WebRequest request) {
        return error(exception.getStatus(), exception.getCode(), exception.getMessage(),
                exception.getDetails(), new HttpHeaders(), request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraints(ConstraintViolationException exception, WebRequest request) {
        Map<String, String> details = new TreeMap<>();
        exception.getConstraintViolations().forEach(violation ->
                details.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));
        return error(HttpStatus.BAD_REQUEST, "ERR_SOLICITUD_INVALIDA", "Revisa los campos del cobro.",
                details, new HttpHeaders(), request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> details = new TreeMap<>();
        exception.getBindingResult().getFieldErrors().forEach(field ->
                details.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return error(status, "ERR_SOLICITUD_INVALIDA", "Revisa los campos del cobro.", details, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return error(status, "ERR_SOLICITUD_INVALIDA", "El JSON no es valido. Verifica los identificadores y el importe.",
                Map.of(), headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return error(status, "ERR_SOLICITUD_INVALIDA", "El identificador de la solicitud no es valido.",
                Map.of(), headers, request);
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class})
    public ResponseEntity<Object> handleDatabaseFailure(Exception exception, WebRequest request) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "ERR_BD_NO_DISPONIBLE",
                "No fue posible acceder a la base de datos.", Map.of(), new HttpHeaders(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception exception, WebRequest request) {
        logger.error("Error inesperado al procesar una solicitud de cobros", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_INTERNO", "Error interno del servidor.",
                Map.of(), new HttpHeaders(), request);
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ConcurrencyFailureException.class, QueryTimeoutException.class})
    public ResponseEntity<Object> handleConflict(Exception exception, WebRequest request) {
        return error(HttpStatus.CONFLICT, "ERR_CONFLICTO_ESTADO",
                "La operacion entra en conflicto con otro cobro o turno. Consulta su estado antes de reintentar.",
                Map.of(), new HttpHeaders(), request);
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
                .body(new CobroError(code, message, path, Instant.now().toString(), details));
    }

    public record CobroError(String error_code, String message, String path, String timestamp,
            Map<String, String> details) {
    }
}
