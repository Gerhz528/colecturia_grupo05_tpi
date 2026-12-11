package com.colecturia.backend.notificaciones;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.*;

class ClienteMensajeriaTests {
    static final ObjectMapper JSON = JsonMapper.builder().build();
    static final String CLAVE_PRUEBA = "CLAVE_SINTETICA_SIN_VALOR";
    HttpServer servidor;
    ExecutorService ejecutor;
    URI url;
    volatile int estado = 201;
    volatile String respuesta = "{\"ok\":true,\"id_mensaje\":\"123\",\"origen\":\"Colecturia\"}";
    volatile long demora;
    List<String> cuerpos = new CopyOnWriteArrayList<>();
    List<String> claves = new CopyOnWriteArrayList<>();
    List<String> tipos = new CopyOnWriteArrayList<>();

    @BeforeEach void iniciar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ejecutor = Executors.newCachedThreadPool();
        servidor.setExecutor(ejecutor);
        servidor.createContext("/api/v1/integracion/notificaciones", intercambio -> {
            cuerpos.add(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            claves.add(intercambio.getRequestHeaders().getFirst("X-API-Key"));
            tipos.add(intercambio.getRequestHeaders().getFirst("Content-Type"));
            try {
                if (demora > 0) Thread.sleep(demora);
                byte[] datos = respuesta.getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(estado, datos.length);
                intercambio.getResponseBody().write(datos);
            } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
            finally { intercambio.close(); }
        });
        servidor.start();
        url = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/api/v1/integracion/notificaciones");
    }

    @AfterEach void cerrar() { servidor.stop(0); ejecutor.shutdownNow(); }

    static NotificacionesProperties propiedades(URI url, boolean habilitadas, int maxIntentos, int lote, Duration timeout) {
        return new NotificacionesProperties(habilitadas, url, CLAVE_PRUEBA, "Colecturia", null,
                Duration.ofSeconds(1), timeout, maxIntentos, lote, 15000, Duration.ofSeconds(30), Duration.ofMinutes(30), "");
    }

    ClienteMensajeria cliente(boolean habilitadas, Duration timeout) {
        return new ClienteMensajeria(propiedades(url, habilitadas, 5, 1, timeout), JSON,
                HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build());
    }

    static AvisoPendiente aviso() {
        UUID cobro = UUID.randomUUID();
        return new AvisoPendiente(UUID.randomUUID(), UUID.randomUUID(), "Colecturia", "Confirmación de pago",
                "Pago de USD 4.25 confirmado.", "titular@example.org", "colecturia-cobro-" + cobro, 1);
    }

    @ParameterizedTest @CsvSource({"201,false", "200,true"})
    void acceptsCreatedAndDeduplicatedResponsesAndSendsTheExactContract(int codigo, boolean repetido) {
        estado = codigo;
        respuesta = "{\"ok\":true,\"id_mensaje\":\"123\",\"origen\":\"Colecturia\",\"deduplicated\":" + repetido + "}";
        var aviso = aviso();
        var resultado = cliente(true, Duration.ofSeconds(2)).enviar(aviso);
        assertThat(resultado.aceptada()).isTrue();
        assertThat(resultado.idMensaje()).isEqualTo("123");
        assertThat(resultado.http()).isEqualTo(codigo);
        var recibido = JSON.readTree(cuerpos.get(0));
        assertThat(recibido.size()).isEqualTo(5);
        assertThat(recibido.path("origen").asText()).isEqualTo(aviso.origen());
        assertThat(recibido.path("asunto").asText()).isEqualTo(aviso.asunto());
        assertThat(recibido.path("cuerpo").asText()).isEqualTo(aviso.cuerpo());
        assertThat(recibido.path("destinatario").asText()).isEqualTo(aviso.destinatario());
        assertThat(recibido.path("clave_idempotencia").asText()).isEqualTo(aviso.clave());
        assertThat(claves).containsExactly(CLAVE_PRUEBA);
        assertThat(tipos).containsExactly("application/json");
    }

    @ParameterizedTest @CsvSource({"401,false", "403,false", "409,false", "415,false", "422,false", "503,true", "500,true", "429,true", "302,false"})
    void classifiesFailuresWithoutExposingExternalBodies(int codigo, boolean reintentable) {
        estado = codigo;
        respuesta = "ERROR PRIVADO " + CLAVE_PRUEBA;
        var resultado = cliente(true, Duration.ofSeconds(2)).enviar(aviso());
        assertThat(resultado.aceptada()).isFalse();
        assertThat(resultado.reintentable()).isEqualTo(reintentable);
        assertThat(resultado.error()).isEqualTo("MENSAJERIA_HTTP_" + codigo).doesNotContain(CLAVE_PRUEBA);
        assertThat(cuerpos).hasSize(1); // tampoco sigue redirecciones
    }

    @ParameterizedTest @ValueSource(strings = {
            "no es JSON", "{}", "null", "{\"ok\":false}",
            "{\"ok\":true,\"id_mensaje\":\"123\",\"origen\":\"Otro\"}"
    }) void doesNotMarkMalformedAcknowledgementsAsAccepted(String cuerpo) {
        respuesta = cuerpo;
        var resultado = cliente(true, Duration.ofSeconds(2)).enviar(aviso());
        assertThat(resultado.aceptada()).isFalse();
        assertThat(resultado.reintentable()).isTrue();
        assertThat(resultado.error()).isEqualTo("RESPUESTA_INVALIDA");
    }

    @Test void repeatedSuccessMustExplicitlyConfirmDeduplication() {
        estado = 200;
        assertThat(cliente(true, Duration.ofSeconds(2)).enviar(aviso()).aceptada()).isFalse();
    }

    @Test void disabledClientDoesNotOpenAConnection() {
        assertThat(cliente(false, Duration.ofSeconds(1)).enviar(aviso()).error()).isEqualTo("ENVIO_DESACTIVADO");
        assertThat(cuerpos).isEmpty();
    }

    @Test void requestAndBodyHaveABoundedWait() {
        demora = 1200;
        var resultado = cliente(true, Duration.ofMillis(150)).enviar(aviso());
        assertThat(resultado.aceptada()).isFalse();
        assertThat(resultado.reintentable()).isTrue();
    }

    @Test void productionConfigurationRequiresHttpsAndDoesNotPrintTheKey() {
        var propiedades = propiedades(url, true, 5, 1, Duration.ofSeconds(2));
        assertThatThrownBy(propiedades::validar).isInstanceOf(IllegalArgumentException.class);
        assertThat(propiedades.toString()).doesNotContain(CLAVE_PRUEBA);
        var sinClave = new NotificacionesProperties(true, URI.create("https://mensajeria.example.org/send"), "",
                "Colecturia", null, Duration.ofSeconds(1), Duration.ofSeconds(2), 5, 1, 15000,
                Duration.ofSeconds(30), Duration.ofMinutes(30), "");
        assertThatThrownBy(sinClave::validar).isInstanceOf(IllegalArgumentException.class);
    }
}
