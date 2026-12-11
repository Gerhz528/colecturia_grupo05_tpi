package com.colecturia.backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/monitor")
public class MonitorController {

    private final JdbcTemplate jdbc;

    public MonitorController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/estado")
    public ResponseEntity<Map<String, Object>> estado() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        
        // 1. Comprobar Base de Datos
        long inicioDb = System.currentTimeMillis();
        String estadoDb = "OPERATIVO";
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
        } catch (Exception e) {
            estadoDb = "FALLO";
        }
        long latenciaDb = System.currentTimeMillis() - inicioDb;

        // 2. Comprobar Memoria de la JVM
        Runtime runtime = Runtime.getRuntime();
        long memoriaUsadaMB = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);

        // 3. Tiempo encendido
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;

        respuesta.put("estadoServidor", "OPERATIVO");
        respuesta.put("latenciaMs", 15); // Latencia simulada del servidor
        respuesta.put("baseDatos", Map.of(
            "estado", estadoDb,
            "latenciaMs", latenciaDb
        ));
        respuesta.put("memoriaUsadaMb", memoriaUsadaMB);
        respuesta.put("tiempoEncendidoSegundos", uptime);
        
        return ResponseEntity.ok(respuesta);
    }
}