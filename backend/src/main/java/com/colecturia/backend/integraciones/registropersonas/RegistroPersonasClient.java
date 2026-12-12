package com.colecturia.backend.integraciones.registropersonas;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Component
public class RegistroPersonasClient {

    private final RestClient cliente;
    private final String url;
    private final String token;

    public RegistroPersonasClient(
            @Value("${colecturia.integraciones.registro-personas.url:}")
            String url,

            @Value("${colecturia.integraciones.registro-personas.clave-externa:}")
            String token) {

        this.url = url;
        this.token = token;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        JdkClientHttpRequestFactory factory =
                new JdkClientHttpRequestFactory(httpClient);

        factory.setReadTimeout(Duration.ofSeconds(10));

        this.cliente = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public PersonaExternaDto consultarPersona(
            String identificador) {

        if (identificador == null || identificador.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador es obligatorio"
            );
        }

        if (url.isBlank() || token.isBlank()) {
            throw new IllegalStateException(
                    "Integracion con Registro de Personas no configurada"
            );
        }

        if (!url.startsWith("https://")) {
            throw new IllegalStateException(
                    "Registro de Personas requiere HTTPS"
            );
        }

        PersonaExternaDto persona = cliente.get()
                .uri(url, identificador)
                .headers(headers -> headers.setBearerAuth(token))
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(PersonaExternaDto.class);

        if (persona == null) {
            throw new IllegalStateException(
                    "Registro de Personas devolvio una respuesta vacia"
            );
        }

        return persona;
    }
}
