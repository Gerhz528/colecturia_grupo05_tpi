package com.colecturia.backend.security;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/** Firma JWT reales y publica solo sus claves publicas en un servidor JWKS de prueba. */
@SpringJUnitConfig(SecurityIntegrationTests.TestConfiguration.class)
@WebAppConfiguration
class SecurityIntegrationTests {

    private static final String ISSUER = "https://identidad.example.test/realms/colecturia";
    private static final String AUDIENCE = "colecturia-api";
    private static final RSAKey SIGNING_KEY;
    private static final RSAKey OTHER_KEY;
    private static final HttpServer JWKS_SERVER;

    static {
        try {
            SIGNING_KEY = new RSAKeyGenerator(2048).keyID("test-key").generate();
            OTHER_KEY = new RSAKeyGenerator(2048).keyID("test-key").generate();
            JWKS_SERVER = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            JWKS_SERVER.createContext("/certs", exchange -> {
                byte[] body = new JWKSet(SIGNING_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(body);
                }
            });
            JWKS_SERVER.createContext("/unavailable", exchange -> {
                exchange.sendResponseHeaders(503, -1);
                exchange.close();
            });
            JWKS_SERVER.start();
        } catch (JOSEException | IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @DynamicPropertySource
    static void securityProperties(DynamicPropertyRegistry registry) {
        registry.add("app.security.issuer-uri", () -> ISSUER);
        registry.add("app.security.jwk-set-uri", () -> jwksUrl("/certs"));
        registry.add("app.security.audience", () -> AUDIENCE);
        registry.add("app.security.cors-allowed-origins", () -> "http://localhost:5173");
    }

    @BeforeEach
    void setUp() {
        mvc = webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterAll
    static void stopServer() {
        JWKS_SERVER.stop(0);
    }

    @Test
    void missingTokenReturnsJson401WithoutLoginRedirect() throws Exception {
        mvc.perform(get("/api/v1/sesion"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.error_code").value("ERR_NO_AUTENTICADO"))
                .andExpect(jsonPath("$.path").value("/api/v1/sesion"));
    }

    @Test
    void validMemberTokenReturnsItsIdentityWithoutCreatingHttpSession() throws Exception {
        var result = mvc.perform(get("/api/v1/sesion").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + token(builder -> builder.claim("realm_access", Map.of("roles", List.of("MIEMBRO"))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sujeto").value("usuario-prueba"))
                .andExpect(jsonPath("$.emisor").value(ISSUER))
                .andExpect(jsonPath("$.nombre_usuario").value("alejandro.prueba"))
                .andExpect(jsonPath("$.roles", contains("MIEMBRO")))
                .andExpect(jsonPath("$.access_token").doesNotExist())
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"COLECTOR", "COLECTOR_GENERAL"})
    void collectorRolesCanAccessRestrictedEndpoint(String role) throws Exception {
        mvc.perform(get("/api/v1/seguridad/prueba-colector").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + token(builder -> builder.claim("realm_access", Map.of("roles", List.of(role))))))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"MIEMBRO", "ADMIN_TECNICO"})
    void otherRolesCannotPerformCollectorOperations(String role) throws Exception {
        mvc.perform(get("/api/v1/seguridad/prueba-colector").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + token(builder -> builder.claim("realm_access", Map.of("roles", List.of(role))))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error_code").value("ERR_ACCESO_DENEGADO"));
    }

    @Test
    void acceptsRolesFromTheConfiguredClient() throws Exception {
        mvc.perform(get("/api/v1/seguridad/prueba-colector").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + token(builder -> builder.claim("resource_access",
                                Map.of(AUDIENCE, Map.of("roles", List.of("COLECTOR")))))))
                .andExpect(status().isOk());
    }

    @Test
    void ignoresOtherClientRolesUnknownRolesAndScopePrivilegeAttempts() throws Exception {
        String jwt = token(builder -> builder
                .claim("resource_access", Map.of("otra-api", Map.of("roles", List.of("COLECTOR"))))
                .claim("realm_access", Map.of("roles", List.of("ADMIN", "ROLE_COLECTOR")))
                .claim("roles", List.of("COLECTOR"))
                .claim("scope", "COLECTOR"));
        mvc.perform(get("/api/v1/sesion").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").isEmpty());
        mvc.perform(get("/api/v1/seguridad/prueba-colector").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void malformedRoleClaimsDoNotCauseServerErrorsOrGrantPermissions() throws Exception {
        mvc.perform(get("/api/v1/seguridad/prueba-colector").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + token(builder -> builder.claim("realm_access", Map.of("roles", "COLECTOR")))))
                .andExpect(status().isForbidden());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        rejected(builder -> builder.expirationTime(Date.from(Instant.now().minusSeconds(300))));
    }

    @Test
    void tokenNotYetValidIsRejected() throws Exception {
        rejected(builder -> builder.notBeforeTime(Date.from(Instant.now().plusSeconds(300))));
    }

    @Test
    void wrongIssuerIsRejected() throws Exception {
        rejected(builder -> builder.issuer("https://otro.example.test/realms/colecturia"));
    }

    @Test
    void wrongAudienceIsRejected() throws Exception {
        rejected(builder -> builder.audience("otra-api"));
    }

    @Test
    void tokenWithoutExpirationIsRejected() throws Exception {
        rejected(builder -> builder.expirationTime(null));
    }

    @Test
    void tokenWithoutSubjectIsRejected() throws Exception {
        rejected(builder -> builder.subject(null));
    }

    @Test
    void idTokenCannotBeUsedAsAccessToken() throws Exception {
        rejected(builder -> builder.claim("typ", "ID"));
    }

    @Test
    void tamperedSignatureIsRejected() throws Exception {
        mvc.perform(get("/api/v1/sesion").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + sign(claims().build(), OTHER_KEY)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void malformedTokenIsRejected() throws Exception {
        mvc.perform(get("/api/v1/sesion").header(HttpHeaders.AUTHORIZATION, "Bearer token-invalido"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unlistedRoutesRemainDenied() throws Exception {
        mvc.perform(get("/api/v1/no-publicado").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + token(builder -> builder.claim("realm_access", Map.of("roles", List.of("COLECTOR_GENERAL"))))))
                .andExpect(status().isForbidden());
    }

    @Test
    void allowsPreflightFromTheConfiguredFrontendWithoutAuthentication() throws Exception {
        mvc.perform(options("/api/v1/sesion")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    void rejectsPreflightFromAnUntrustedOrigin() throws Exception {
        mvc.perform(options("/api/v1/sesion")
                        .header(HttpHeaders.ORIGIN, "https://otro.example.test")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void identityProviderFailureDoesNotAuthenticateAndReturns503() throws Exception {
        JwtDecoder decoder = new SecurityConfig().jwtDecoder(new ApiSecurityProperties(
                ISSUER, jwksUrl("/unavailable"), AUDIENCE, List.of("http://localhost:5173")));
        JwtAuthenticationProvider provider = new JwtAuthenticationProvider(decoder);
        Throwable failure = catchThrowable(() -> provider.authenticate(new BearerTokenAuthenticationToken(token(builder -> {}))));
        assertThat(failure).isInstanceOf(AuthenticationServiceException.class);

        MockHttpServletResponse response = new MockHttpServletResponse();
        context.getBean(ApiSecurityErrors.class).unauthorized(new MockHttpServletRequest("GET", "/api/v1/sesion"),
                response, (AuthenticationServiceException) failure);
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentAsString()).contains("ERR_DEPENDENCIA_EXTERNA").doesNotContain("stackTrace");
    }

    private void rejected(Consumer<JWTClaimsSet.Builder> customize) throws Exception {
        mvc.perform(get("/api/v1/sesion").header(HttpHeaders.AUTHORIZATION, "Bearer " + token(customize)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error_code").value("ERR_NO_AUTENTICADO"));
    }

    private static JWTClaimsSet.Builder claims() {
        Instant now = Instant.now();
        return new JWTClaimsSet.Builder()
                .issuer(ISSUER).subject("usuario-prueba").audience(AUDIENCE)
                .issueTime(Date.from(now.minusSeconds(10)))
                .expirationTime(Date.from(now.plusSeconds(600)))
                .claim("typ", "Bearer")
                .claim("preferred_username", "alejandro.prueba")
                .claim("name", "Alejandro de prueba");
    }

    private static String token(Consumer<JWTClaimsSet.Builder> customize) throws JOSEException {
        JWTClaimsSet.Builder builder = claims();
        customize.accept(builder);
        return sign(builder.build(), SIGNING_KEY);
    }

    private static String sign(JWTClaimsSet claims, RSAKey key) throws JOSEException {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(key.getKeyID()).type(JOSEObjectType.JWT).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String jwksUrl(String path) {
        return "http://127.0.0.1:" + JWKS_SERVER.getAddress().getPort() + path;
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({SecurityConfig.class, ApiSecurityErrors.class, SessionController.class})
    static class TestConfiguration {
        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }
}
