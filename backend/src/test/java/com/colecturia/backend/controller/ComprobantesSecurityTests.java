package com.colecturia.backend.controller;

import com.colecturia.backend.SeguridadOidcConfig;
import com.colecturia.backend.RevocacionTokenService;
import com.colecturia.backend.dto.ComprobanteConsultaResponse;
import com.colecturia.backend.exception.CobroExceptionHandler;
import com.colecturia.backend.service.CobroService;
import com.colecturia.backend.service.ComprobanteService;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.math.BigDecimal;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/** Usa la configuracion real del equipo con claves RSA locales, sin contactar Keycloak. */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = ComprobantesSecurityTests.Config.class)
@WebAppConfiguration
@ActiveProfiles("oidc")
class ComprobantesSecurityTests {
    static final String ISSUER = "https://identidad.example.invalid/realms/colecturia";
    static final UUID ID = UUID.fromString("10000000-0000-4000-8000-000000000003");
    @Autowired private WebApplicationContext context;
    @Autowired private ComprobanteService service;
    @Autowired private RevocacionTokenService revocacion;
    @Autowired private KeyPair keys;
    private MockMvc mvc;

    @BeforeEach void prepare() {
        reset(service, revocacion);
        when(service.verificar(ID)).thenReturn(Map.of("qr", ID, "estado", "VALIDO"));
        when(service.consultar(eq(ID), any())).thenReturn(new ComprobanteConsultaResponse(ID,ID,"IT-1","Persona sintetica",
                "EFECTIVO",new BigDecimal("13.50"),LocalDateTime.of(2026,12,9,9,0),List.of(),"VALIDO",null,"https://example.invalid/qr/"+ID));
        when(service.descargar(eq(ID),any())).thenReturn("%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        mvc = webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test void publicQrDoesNotRequireTokenAndDoesNotCache() throws Exception {
        mvc.perform(get("/api/v1/public/qr/"+ID)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.estado").value("VALIDO"));
        verifyNoInteractions(revocacion);
    }

    @Test void publicQrErrorsKeepStatusAndStandardJson() throws Exception {
        when(service.verificar(ID)).thenThrow(com.colecturia.backend.exception.CobroException.notFound("Codigo QR no encontrado"));
        mvc.perform(get("/api/v1/public/qr/"+ID)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error_code").value("ERR_RECURSO_NO_ENCONTRADO"));
        mvc.perform(get("/api/v1/public/qr/no-es-uuid")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error_code").value("ERR_SOLICITUD_INVALIDA"));
    }

    @Test void authenticatedReceiptPreservesExistingFieldsAndAddsState() throws Exception {
        mvc.perform(get("/api/v1/cobros/"+ID).header("Authorization","Bearer "+jwt(keys,Instant.now().plusSeconds(300))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cobroId").value(ID.toString()))
                .andExpect(jsonPath("$.codigoQr").value(ID.toString())).andExpect(jsonPath("$.total").value(13.5))
                .andExpect(jsonPath("$.estado").value("VALIDO")).andExpect(jsonPath("$.urlVerificacion").exists());
    }

    @Test void businessAuthorizationStillReturns403WithValidJwt() throws Exception {
        when(service.consultar(eq(ID),any())).thenThrow(com.colecturia.backend.exception.CobroException.forbidden("Comprobante ajeno"));
        mvc.perform(get("/api/v1/cobros/"+ID).header("Authorization","Bearer "+jwt(keys,Instant.now().plusSeconds(300))))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.error_code").value("ERR_ACCESO_DENEGADO"));
    }

    @Test void revokedTokenCannotReadReceipt() throws Exception {
        when(revocacion.estaRevocado(any(Jwt.class))).thenReturn(true);
        mvc.perform(get("/api/v1/cobros/"+ID).header("Authorization","Bearer "+jwt(keys,Instant.now().plusSeconds(300))))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate","Bearer error=\"invalid_token\""));
        verifyNoInteractions(service);
    }

    @Test void unavailableRedisPreventsPrivateReceiptAccess() throws Exception {
        when(revocacion.estaRevocado(any(Jwt.class)))
                .thenThrow(new DataAccessResourceFailureException("Redis sintetico no disponible"));
        mvc.perform(get("/api/v1/cobros/"+ID).header("Authorization","Bearer "+jwt(keys,Instant.now().plusSeconds(300))))
                .andExpect(status().isServiceUnavailable());
        verifyNoInteractions(service);
    }

    @Test void receiptAndPdfStillRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/cobros/"+ID)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/cobros/"+ID).header("X-Operador-Local",ID.toString())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/cobros/"+ID+"/pdf")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/sesion/me")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void exceptionDoesNotOpenOtherPublicPaths() throws Exception {
        mvc.perform(get("/api/v1/public/otra-ruta")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/public/qr/"+ID+"/extra")).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void locallySignedValidJwtCanDownloadPdf() throws Exception {
        mvc.perform(get("/api/v1/cobros/"+ID+"/pdf").header("Authorization","Bearer "+jwt(keys,Instant.now().plusSeconds(300))))
                .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition","attachment; filename=\"comprobante-"+ID+".pdf\""))
                .andExpect(header().string("Cache-Control","no-store"));
    }

    @Test void expiredAndIncorrectlySignedTokensAreRejected() throws Exception {
        mvc.perform(get("/api/v1/cobros/"+ID).header("Authorization","Bearer "+jwt(keys,Instant.now().minusSeconds(180))))
                .andExpect(status().isUnauthorized());
        KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA"); generator.initialize(2048);
        mvc.perform(get("/api/v1/cobros/"+ID).header("Authorization","Bearer "+jwt(generator.generateKeyPair(),Instant.now().plusSeconds(300))))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void pdfBusinessErrorsRemainJsonWithTheirOriginalStatus() throws Exception {
        when(service.descargar(eq(ID),any())).thenThrow(com.colecturia.backend.exception.CobroException.conflict("Comprobante anulado"));
        mvc.perform(get("/api/v1/cobros/"+ID+"/pdf").accept("application/pdf")
                .header("Authorization","Bearer "+jwt(keys,Instant.now().plusSeconds(300))))
                .andExpect(status().isConflict()).andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.error_code").value("ERR_CONFLICTO_ESTADO"));
    }

    private String jwt(KeyPair pair, Instant expires) throws Exception {
        var claims=new JWTClaimsSet.Builder().subject(ID.toString()).issuer(ISSUER).audience("colecturia-api")
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(Instant.now().minusSeconds(3600))).expirationTime(Date.from(expires)).build();
        SignedJWT token=new SignedJWT(new JWSHeader(JWSAlgorithm.RS256),claims);
        token.sign(new RSASSASigner(pair.getPrivate())); return token.serialize();
    }

    @Configuration @EnableWebMvc @EnableWebSecurity @Import(SeguridadOidcConfig.class)
    static class Config {
        @Bean KeyPair keys() throws Exception { var g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);return g.generateKeyPair(); }
        @Bean JwtDecoder decoder(KeyPair pair) {
            NimbusJwtDecoder decoder=NimbusJwtDecoder.withPublicKey((RSAPublicKey)pair.getPublic()).build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER)); return decoder;
        }
        @Bean ComprobanteService comprobantes() { return mock(ComprobanteService.class); }
        @Bean RevocacionTokenService revocacion() { return mock(RevocacionTokenService.class); }
        @Bean CobroService cobros() { return mock(CobroService.class); }
        @Bean CobroController cobroController(CobroService c,ComprobanteService p) { return new CobroController(c,p); }
        @Bean VerificacionQrController qrController(ComprobanteService p) { return new VerificacionQrController(p); }
        @Bean CobroExceptionHandler errors() { return new CobroExceptionHandler(); }
    }
}
