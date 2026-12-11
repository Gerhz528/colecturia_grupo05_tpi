package com.colecturia.backend.notificaciones;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class ProcesadorNotificaciones {
    private static final Logger LOG = LoggerFactory.getLogger(ProcesadorNotificaciones.class);
    private final NotificacionesProperties configuracion;
    private final NotificacionRepository avisos;
    private final ClienteMensajeria mensajeria;

    public ProcesadorNotificaciones(NotificacionesProperties configuracion, NotificacionRepository avisos,
            ClienteMensajeria mensajeria) {
        this.configuracion = configuracion;
        this.avisos = avisos;
        this.mensajeria = mensajeria;
    }

    @Scheduled(fixedDelayString="${colecturia.notificaciones.intervalo-ms:15000}",
            initialDelayString="${colecturia.notificaciones.intervalo-ms:15000}")
    public void ejecutar() {
        try { procesarLote(); }
        catch (RuntimeException ex) {
            // El siguiente ciclo recupera las reservas vencidas; no se vuelcan mensajes ni credenciales.
            LOG.error("No se pudo completar el lote de notificaciones; se conserva su estado en PostgreSQL.");
        }
    }

    public int procesarLote() {
        if (!configuracion.habilitadas()) return 0;
        int procesadas = 0;
        for (int i = 0; i < configuracion.lote() && !Thread.currentThread().isInterrupted(); i++) {
            var reservada = avisos.reservar(configuracion.timeoutSolicitud().multipliedBy(2).plusSeconds(10),
                    configuracion.maxIntentos(), configuracion.destinatarioPermitido() == null ? ""
                            : configuracion.destinatarioPermitido().strip());
            if (reservada.isEmpty()) break;
            var aviso = reservada.get();
            var resultado = mensajeria.enviar(aviso);
            long factor = 1L << Math.min(aviso.intentos() - 1, 20);
            Duration demora = configuracion.reintentoInicial().multipliedBy(factor);
            if (demora.compareTo(configuracion.reintentoMaximo()) > 0) demora = configuracion.reintentoMaximo();
            avisos.completar(aviso, resultado, configuracion.maxIntentos(), demora);
            procesadas++;
            // Credenciales rechazadas afectan a todo el lote, no solo al primer destinatario.
            if (Integer.valueOf(401).equals(resultado.http()) || Integer.valueOf(403).equals(resultado.http())
                    || "ERROR_TLS".equals(resultado.error())) break;
        }
        return procesadas;
    }
}
