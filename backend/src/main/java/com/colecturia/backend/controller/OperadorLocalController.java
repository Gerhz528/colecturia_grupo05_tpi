package com.colecturia.backend.controller;

import com.colecturia.backend.service.OperadorLocalService;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("dev-local & !oidc")
@RequestMapping("/api/v1/local/operadores")
public class OperadorLocalController {
    private final OperadorLocalService operadores;
    public OperadorLocalController(OperadorLocalService operadores) { this.operadores = operadores; }

    @GetMapping
    public ResponseEntity<List<OperadorLocalService.Operador>> listar() {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(operadores.listar());
    }
}
