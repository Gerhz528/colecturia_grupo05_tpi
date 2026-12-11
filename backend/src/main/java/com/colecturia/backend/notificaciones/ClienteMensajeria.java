package com.colecturia.backend.notificaciones;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.util.LinkedHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.TrustManagerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class ClienteMensajeria {
    private final NotificacionesProperties configuracion;
    private final ObjectMapper json;
    private final HttpClient http;

    @Autowired
    public ClienteMensajeria(NotificacionesProperties configuracion, ObjectMapper json) {
        this(configuracion, json, crearHttp(configuracion));
    }

    // Permite verificar el contrato contra un servidor HTTP local en las pruebas.
    ClienteMensajeria(NotificacionesProperties configuracion, ObjectMapper json, HttpClient http) {
        this.configuracion = configuracion;
        this.json = json;
        this.http = http;
    }

    public record Resultado(boolean aceptada, boolean reintentable, String idMensaje,
            Integer http, String error) {
        static Resultado fallo(boolean reintentable, Integer http, String error) {
            return new Resultado(false, reintentable, null, http, error);
        }
    }

    public Resultado enviar(AvisoPendiente aviso) {
        if (!configuracion.habilitadas()) return Resultado.fallo(false, null, "ENVIO_DESACTIVADO");
        var contenido = new LinkedHashMap<String, String>();
        contenido.put("origen", aviso.origen());
        contenido.put("asunto", aviso.asunto());
        contenido.put("cuerpo", aviso.cuerpo());
        contenido.put("destinatario", aviso.destinatario());
        contenido.put("clave_idempotencia", aviso.clave());
        var solicitud = HttpRequest.newBuilder(configuracion.url())
                .timeout(configuracion.timeoutSolicitud())
                .header("X-API-Key", configuracion.apiKey())
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(contenido), StandardCharsets.UTF_8))
                .build();
        var pendiente = http.sendAsync(solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        try {
            var respuesta = pendiente.get(configuracion.timeoutSolicitud().toMillis(), TimeUnit.MILLISECONDS);
            int estado = respuesta.statusCode();
            if (estado != 200 && estado != 201) {
                return Resultado.fallo(estado == 408 || estado == 429 || estado >= 500,
                        estado, "MENSAJERIA_HTTP_" + estado);
            }
            // No se guardan ni registran cuerpos de error que puedan contener datos privados.
            if (respuesta.body().length() > 65536) return Resultado.fallo(true, estado, "RESPUESTA_INVALIDA");
            try {
                var datos = json.readTree(respuesta.body());
                var id = datos.path("id_mensaje");
                String idMensaje = id.isTextual() || id.isIntegralNumber() ? id.asText() : "";
                if (!datos.path("ok").asBoolean(false) || idMensaje.isBlank() || idMensaje.length() > 255
                        || !aviso.origen().equals(datos.path("origen").asText())
                        || (estado == 200 && !datos.path("deduplicated").asBoolean(false))) {
                    return Resultado.fallo(true, estado, "RESPUESTA_INVALIDA");
                }
                return new Resultado(true, false, idMensaje, estado, null);
            } catch (RuntimeException ex) {
                return Resultado.fallo(true, estado, "RESPUESTA_INVALIDA");
            }
        } catch (TimeoutException ex) {
            pendiente.cancel(true);
            return Resultado.fallo(true, null, "TIEMPO_AGOTADO");
        } catch (InterruptedException ex) {
            pendiente.cancel(true);
            Thread.currentThread().interrupt();
            return Resultado.fallo(true, null, "ENVIO_INTERRUMPIDO");
        } catch (ExecutionException ex) {
            for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
                if (causa instanceof SSLException) return Resultado.fallo(false, null, "ERROR_TLS");
            }
            return Resultado.fallo(true, null, "SERVICIO_NO_DISPONIBLE");
        }
    }

    private static HttpClient crearHttp(NotificacionesProperties propiedades) {
        propiedades.validar();
        if (!propiedades.habilitadas()) return null;
        var builder = HttpClient.newBuilder().connectTimeout(propiedades.timeoutConexion())
                .followRedirects(HttpClient.Redirect.NEVER);
        if (propiedades.caPem() != null && !propiedades.caPem().toString().isBlank()) {
            try (var archivo = Files.newInputStream(propiedades.caPem())) {
                var certificados = CertificateFactory.getInstance("X.509").generateCertificates(archivo);
                if (certificados.isEmpty()) throw new IOException("Certificado vacio");
                var almacen = KeyStore.getInstance(KeyStore.getDefaultType());
                almacen.load(null, null);
                int indice = 0;
                for (var certificado : certificados) almacen.setCertificateEntry("mensajeria-" + indice++, certificado);
                var confianza = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                confianza.init(almacen);
                var tls = SSLContext.getInstance("TLS");
                tls.init(null, confianza.getTrustManagers(), null);
                builder.sslContext(tls);
            } catch (Exception ex) {
                throw new IllegalArgumentException("No se pudo cargar NOTIFICACIONES_CA_PEM. Usa certificados publicos PEM validos.");
            }
        }
        // Se mantienen las comprobaciones de cadena y nombre del servidor HTTPS.
        return builder.build();
    }
}
