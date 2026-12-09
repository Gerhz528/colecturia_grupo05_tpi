package com.colecturia.backend;

import java.time.Duration;
import java.time.Instant;

import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
@Profile("oidc")
public class RevocacionTokenService {

    private final StringRedisTemplate redis;

    public RevocacionTokenService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void revocar(Jwt jwt) {

        String clave = obtenerClave(jwt);

        if (jwt.getExpiresAt() == null) {
            throw new IllegalArgumentException(
                    "El token no tiene fecha de expiracion"
            );
        }

        Duration ttl = Duration.between(
                Instant.now(),
                jwt.getExpiresAt().plusSeconds(65)
        );

        if (!ttl.isNegative() && !ttl.isZero()) {
            redis.opsForValue().set(
                    clave,
                    "revocado",
                    ttl
            );
        }
    }

    public boolean estaRevocado(Jwt jwt) {

        String clave = obtenerClave(jwt);

        return Boolean.TRUE.equals(redis.hasKey(clave));
    }

    private String obtenerClave(Jwt jwt) {

        if (jwt.getId() == null || jwt.getId().isBlank()
                || jwt.getIssuer() == null) {
            throw new IllegalArgumentException(
                    "Token sin identificador o emisor"
            );
        }

        return "colecturia:jwt:revocado:"
                + jwt.getIssuer()
                + ":"
                + jwt.getId();
    }
}
