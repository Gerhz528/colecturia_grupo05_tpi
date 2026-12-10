package com.colecturia.backend;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("oidc")
@RequestMapping("/api/v1/sesion")
public class CierreSesionController {

    private final RevocacionTokenService revocacionService;

    public CierreSesionController(
            RevocacionTokenService revocacionService) {

        this.revocacionService = revocacionService;
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(
            @AuthenticationPrincipal Jwt jwt) {

        try {
            revocacionService.revocar(jwt);

            return ResponseEntity.noContent().build();

        } catch (DataAccessException e) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Servicio de revocacion no disponible"
            );

        } catch (IllegalArgumentException e) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Token invalido"
            );
        }
    }
}
