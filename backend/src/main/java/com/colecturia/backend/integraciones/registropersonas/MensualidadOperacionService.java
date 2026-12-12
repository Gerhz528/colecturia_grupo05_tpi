package com.colecturia.backend.integraciones.registropersonas;

import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.service.AccesoCajaService;
import com.colecturia.backend.service.AuditoriaCajaService;
import com.colecturia.backend.integraciones.solvencia.IdentificadorPersonaResolver;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;

@Service
public class MensualidadOperacionService {

    private static final ZoneId ZONA =
            ZoneId.of("America/El_Salvador");

    private final AccesoCajaService acceso;
    private final AuditoriaCajaService auditoria;
    private final RegistroPersonasService registroPersonas;
    private final GeneracionMensualidadService generacion;
    private final IdentificadorPersonaResolver resolver;

    public MensualidadOperacionService(
            AccesoCajaService acceso,
            AuditoriaCajaService auditoria,
            RegistroPersonasService registroPersonas,
            GeneracionMensualidadService generacion,
            IdentificadorPersonaResolver resolver) {

        this.acceso = acceso;
        this.auditoria = auditoria;
        this.registroPersonas = registroPersonas;
        this.generacion = generacion;
        this.resolver = resolver;
    }

    public CuotaResponse consultarCuota(
            String identificador,
            Jwt token) {

        acceso.exigirColector(token);

        String carnet = validarEstudiante(identificador);

        BigDecimal cuota =
                registroPersonas.consultarMensualidad(carnet);

        return new CuotaResponse(
                carnet,
                cuota,
                cuota.signum() > 0
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GeneracionMensualidadService.MensualidadResultado
    generarMensualidad(
            String identificador,
            YearMonth periodo,
            LocalDate fechaVencimiento,
            Jwt token) {

        UUID usuarioId = acceso.exigirColector(token);

        validarPeriodo(periodo, fechaVencimiento);

        String carnet = validarEstudiante(identificador);

        var resultado = generacion.generarMensualidad(
                carnet,
                periodo,
                fechaVencimiento
        );

        // Auditar solamente las obligaciones nuevas.
        if (resultado.creada()) {

            auditoria.registrar(
                    usuarioId,
                    "GENERACION_MENSUALIDAD",
                    "obligacion",
                    resultado.obligacionId(),
                    Map.of(
                            "identificador", carnet,
                            "periodo", periodo.toString(),
                            "monto", resultado.monto(),
                            "fechaVencimiento",
                            fechaVencimiento.toString()
                    )
            );
        }

        return resultado;
    }

    private String validarEstudiante(String identificador) {

        if (identificador == null
                || identificador.isBlank()
                || identificador.trim().length() > 20) {

            throw CobroException.invalid(
                    "identificador",
                    "Identificador institucional invalido."
            );
        }

        var persona = resolver.resolver(
                identificador.trim()
        );

        if (!"ESTUDIANTE".equals(persona.calidad())) {

            throw CobroException.invalid(
                    "identificador",
                    "El titular debe tener calidad de estudiante."
            );
        }

        return persona.carnet();
    }

    private void validarPeriodo(
            YearMonth periodo,
            LocalDate fechaVencimiento) {

        if (periodo == null) {

            throw CobroException.invalid(
                    "periodo",
                    "El periodo es obligatorio."
            );
        }

        if (fechaVencimiento == null) {

            throw CobroException.invalid(
                    "fechaVencimiento",
                    "La fecha de vencimiento es obligatoria."
            );
        }

        YearMonth periodoActual = YearMonth.now(ZONA);

        if (!periodo.equals(periodoActual)) {

            throw CobroException.invalid(
                    "periodo",
                    "Solo se permite generar la mensualidad del mes actual."
            );
        }

        if (fechaVencimiento.isBefore(LocalDate.now(ZONA))) {

            throw CobroException.invalid(
                    "fechaVencimiento",
                    "La fecha de vencimiento no puede estar en el pasado."
            );
        }
    }

    public record CuotaResponse(
            String identificador,
            BigDecimal cuotaMensual,
            boolean requierePago
    ) {
    }
}