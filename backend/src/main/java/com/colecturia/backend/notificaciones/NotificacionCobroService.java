package com.colecturia.backend.notificaciones;

import com.colecturia.backend.dto.ComprobanteResponse;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificacionCobroService {
    private final JdbcTemplate jdbc;
    private final Validator validator;
    private final NotificacionesProperties configuracion;

    public NotificacionCobroService(JdbcTemplate jdbc, Validator validator, NotificacionesProperties configuracion) {
        this.jdbc = jdbc;
        this.validator = validator;
        this.configuracion = configuracion;
    }

    private record Correo(@NotBlank @Email @Size(max = 150) String valor) {}

    @Transactional(propagation = Propagation.MANDATORY)
    public void encolar(UUID personaId, ComprobanteResponse cobro) {
        var correos = jdbc.queryForList("""
                SELECT email FROM usuario WHERE persona_id=? AND activo IS TRUE ORDER BY id LIMIT 2
                """, String.class, personaId);
        String destinatario = correos.size() == 1 ? correos.get(0).strip() : null;
        String error = null;
        if (correos.isEmpty()) error = "TITULAR_SIN_USUARIO_ACTIVO";
        else if (correos.size() > 1) error = "TITULAR_CON_VARIOS_USUARIOS_ACTIVOS";
        else if (!validator.validate(new Correo(destinatario)).isEmpty()
                || destinatario.toLowerCase(Locale.ROOT).endsWith(".invalid")) error = "CORREO_NO_UTILIZABLE";

        String cuerpo = "Se registró un pago en Colecturía.\nComprobante: " + cobro.getCobroId()
                + "\nFecha: " + cobro.getFechaCobro() + " (America/El_Salvador)"
                + "\nImporte: USD " + cobro.getTotal().toPlainString()
                + "\nMedio de pago: " + cobro.getMedioPago() + ".";
        jdbc.update("""
                INSERT INTO notificacion (id, persona_id, tipo, cobro_id, origen, asunto, mensaje,
                    destinatario, clave_idempotencia, estado, ultimo_error, proximo_intento_en, enviada_en)
                VALUES (?, ?, 'CONFIRMACION_PAGO', ?, ?, ?, ?, ?, ?, ?, ?, clock_timestamp(), NULL)
                ON CONFLICT (cobro_id, tipo) DO NOTHING
                """, UUID.randomUUID(), personaId, cobro.getCobroId(), configuracion.origen(),
                "Confirmación de pago en Colecturía", cuerpo, destinatario,
                "colecturia-cobro-" + cobro.getCobroId(), error == null ? "PENDIENTE" : "BLOQUEADA", error);
    }
}
