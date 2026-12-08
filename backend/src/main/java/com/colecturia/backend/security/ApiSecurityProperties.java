package com.colecturia.backend.security;

import java.net.URI;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

@ConfigurationProperties("app.security")
public record ApiSecurityProperties(
        String issuerUri,
        String jwkSetUri,
        String audience,
        List<String> corsAllowedOrigins) {

    public ApiSecurityProperties {
        requireHttpUri(issuerUri, "IDP_ISSUER_URI");
        requireHttpUri(jwkSetUri, "IDP_JWK_SET_URI");
        Assert.hasText(audience, "IDP_AUDIENCE debe indicar la audiencia de la API");
        Assert.notEmpty(corsAllowedOrigins, "CORS_ALLOWED_ORIGINS debe indicar al menos un origen");
        corsAllowedOrigins = List.copyOf(corsAllowedOrigins);
        for (String origin : corsAllowedOrigins) {
            URI uri = requireHttpUri(origin, "CORS_ALLOWED_ORIGINS");
            Assert.isTrue(!origin.contains("*") && (uri.getPath() == null || uri.getPath().isEmpty()),
                    "Los origenes CORS deben ser explicitos y no incluir rutas");
        }
    }

    private static URI requireHttpUri(String value, String setting) {
        Assert.hasText(value, setting + " no puede estar vacio");
        URI uri = URI.create(value);
        Assert.isTrue(("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                        && uri.getHost() != null && uri.getUserInfo() == null
                        && uri.getQuery() == null && uri.getFragment() == null,
                setting + " debe ser una URL HTTP(S) sin credenciales, query ni fragmento");
        return uri;
    }
}
