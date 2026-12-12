package com.colecturia.backend.integraciones.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Configuracion de seguridad aislada para integraciones externas por X-API-Key.
 * No altera la autenticacion de usuarios ni desactiva CSRF globalmente.
 */
@Configuration
public class SeguridadIntegracionesConfig {
    public static final String HEADER_API_KEY = "X-API-Key";
    public static final String ROLE_BIBLIOTECA = "INTEGRACION_BIBLIOTECA";
    public static final String ROLE_REGISTRO_PERSONAS = "INTEGRACION_REGISTRO_PERSONAS";
    public static final String ROLE_REGISTRO_PERSONAS_BEARER =
            "INTEGRACION_REGISTRO_PERSONAS_BEARER";

    @Value("${integraciones.biblioteca.api-key:${BIBLIOTECA_API_KEY:}}")
    private String bibliotecaApiKey;

    @Value("${integraciones.registro-personas.api-key:${REGISTRO_PERSONAS_API_KEY:}}")
    private String registroPersonasApiKey;

    @Bean
    @Order(1)
    public SecurityFilterChain integracionesFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        ApiKeyIntegracionFilter apiKeyFilter = new ApiKeyIntegracionFilter(bibliotecaApiKey, registroPersonasApiKey);
        http
                .securityMatcher(
                        "/api/v1/integraciones/**",
                        "/api/v1/solvencia"
                )
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .addFilterBefore(apiKeyFilter, AuthorizationFilter.class)
                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/solvencia"
                        )
                        .hasRole(ROLE_REGISTRO_PERSONAS_BEARER)

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/integraciones/solvencia/**"
                        )
                        .hasAnyRole(
                                ROLE_BIBLIOTECA,
                                ROLE_REGISTRO_PERSONAS
                        )

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/integraciones/registro-personas/pago-carnet"
                        )
                        .hasRole(ROLE_REGISTRO_PERSONAS_BEARER)

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/integraciones/biblioteca/**"
                        )
                        .hasRole(ROLE_BIBLIOTECA)

                        .anyRequest().denyAll()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                escribirErrorJson(response, objectMapper, HttpServletResponse.SC_UNAUTHORIZED,
                                        "ERR_AUTENTICACION_REQUERIDA", "Credencial de servicio invalida o ausente.",
                                        request.getRequestURI()))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                escribirErrorJson(response, objectMapper, HttpServletResponse.SC_FORBIDDEN,
                                        "ERR_ACCESO_DENEGADO",
                                        "La credencial no tiene permisos para esta operacion.",
                                        request.getRequestURI()))
                );
        return http.build();
    }

    private static void escribirErrorJson(HttpServletResponse response, ObjectMapper objectMapper, int status,
            String code, String message, String path) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        Map<String, Object> body = Map.of(
                "error_code", code,
                "message", message,
                "path", path == null ? "" : path,
                "timestamp", Instant.now().toString(),
                "details", Map.of()
        );
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }

    static class ApiKeyIntegracionFilter extends OncePerRequestFilter {
        private final String bibliotecaApiKey;
        private final String registroPersonasApiKey;

        ApiKeyIntegracionFilter(String bibliotecaApiKey, String registroPersonasApiKey) {
            this.bibliotecaApiKey = normalizar(bibliotecaApiKey);
            this.registroPersonasApiKey = normalizar(registroPersonasApiKey);
        }

        @Override
        protected void doFilterInternal(
                HttpServletRequest request,
                HttpServletResponse response,
                FilterChain filterChain
        ) throws ServletException, IOException {

            String key = request.getHeader(HEADER_API_KEY);

            String authorization =
                    request.getHeader(HttpHeaders.AUTHORIZATION);

            SecurityContextHolder.clearContext();

            // No aceptar dos mecanismos simultaneamente.
            if (key != null && authorization != null) {
                filterChain.doFilter(request, response);
                return;
            }

            // Autenticacion Bearer de Registro de Personas.
            if (authorization != null) {

                if (authorization.regionMatches(
                        true, 0, "Bearer ", 0, 7)) {

                    String token =
                            authorization.substring(7).trim();

                    if (coincide(token, registroPersonasApiKey)) {

                        autenticar(
                                "integracion-registro-personas",
                                ROLE_REGISTRO_PERSONAS_BEARER
                        );
                    }
                }

                // Autenticacion X-API-Key existente.
            } else if (key != null && !key.isBlank()) {

                String trimmedKey = key.trim();

                if (coincide(trimmedKey, bibliotecaApiKey)) {

                    autenticar(
                            "integracion-biblioteca",
                            ROLE_BIBLIOTECA
                    );

                } else if (coincide(
                        trimmedKey,
                        registroPersonasApiKey)) {

                    autenticar(
                            "integracion-registro-personas",
                            ROLE_REGISTRO_PERSONAS
                    );
                }
            }

            filterChain.doFilter(request, response);
        }

        private static void autenticar(String principal, String role) {
            var auth = new UsernamePasswordAuthenticationToken(
                    principal,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + role))
            );
            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        private static boolean coincide(String recibida, String esperada) {
            if (esperada.isEmpty()) {
                return false;
            }
            return MessageDigest.isEqual(
                    recibida.getBytes(StandardCharsets.UTF_8),
                    esperada.getBytes(StandardCharsets.UTF_8)
            );
        }

        private static String normalizar(String value) {
            return value == null ? "" : value.trim();
        }
    }
}
