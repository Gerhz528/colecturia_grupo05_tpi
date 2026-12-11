package com.colecturia.backend.notificaciones;

import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("colecturia.notificaciones")
public record NotificacionesProperties(
        @DefaultValue("false") boolean habilitadas,
        URI url,
        String apiKey,
        @DefaultValue("Colecturia") String origen,
        Path caPem,
        @DefaultValue("3s") Duration timeoutConexion,
        @DefaultValue("8s") Duration timeoutSolicitud,
        @DefaultValue("5") int maxIntentos,
        @DefaultValue("10") int lote,
        @DefaultValue("15000") long intervaloMs,
        @DefaultValue("30s") Duration reintentoInicial,
        @DefaultValue("30m") Duration reintentoMaximo,
        @DefaultValue("") String destinatarioPermitido) {

    @PostConstruct
    public void validar() {
        if (origen == null || origen.isBlank() || origen.length() > 100
                || origen.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Configura un origen de notificaciones de 1 a 100 caracteres.");
        }
        if (maxIntentos < 1 || maxIntentos > 20 || lote < 1 || lote > 100 || intervaloMs < 1000
                || !duracionValida(timeoutConexion, Duration.ofSeconds(30))
                || !duracionValida(timeoutSolicitud, Duration.ofSeconds(60))
                || !duracionValida(reintentoInicial, Duration.ofHours(24))
                || !duracionValida(reintentoMaximo, Duration.ofHours(24))
                || reintentoMaximo.compareTo(reintentoInicial) < 0) {
            throw new IllegalArgumentException("Revisa los limites y tiempos de notificaciones.");
        }
        if (habilitadas && (url == null || !"https".equalsIgnoreCase(url.getScheme())
                || url.getHost() == null || url.getUserInfo() != null || url.getQuery() != null
                || url.getFragment() != null || url.getPath().isBlank())) {
            throw new IllegalArgumentException("NOTIFICACIONES_URL debe ser una URL HTTPS sin credenciales ni parametros.");
        }
        if (habilitadas && (apiKey == null || apiKey.isBlank()
                || apiKey.chars().anyMatch(Character::isISOControl))) {
            throw new IllegalArgumentException("Configura NOTIFICACIONES_API_KEY localmente para habilitar el envio.");
        }
    }

    private boolean duracionValida(Duration valor, Duration maximo) {
        return valor != null && !valor.isNegative() && !valor.isZero() && valor.compareTo(maximo) <= 0;
    }

    @Override public String toString() {
        return "NotificacionesProperties[habilitadas=" + habilitadas + ", apiKey=REDACTADA]";
    }
}
