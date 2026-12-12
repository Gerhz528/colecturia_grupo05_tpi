package com.colecturia.backend.integraciones.registropersonas;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class RegistroPersonasService {

    private final RegistroPersonasClient cliente;

    public RegistroPersonasService(
            RegistroPersonasClient cliente) {

        this.cliente = cliente;
    }

    public PersonaExternaDto consultarPersona(
            String identificador) {

        if (identificador == null || identificador.isBlank()) {
            throw new IllegalArgumentException(
                    "Identificador requerido"
            );
        }

        String codigo = identificador.trim();

        PersonaExternaDto persona =
                cliente.consultarPersona(codigo);

        if (persona == null) {
            throw new IllegalStateException(
                    "Registro de Personas devolvio una respuesta vacia"
            );
        }

        if (!codigo.equals(persona.identificador())) {
            throw new IllegalStateException(
                    "El identificador recibido no coincide"
            );
        }

        if (!"ACTIVO".equals(persona.estado())) {
            throw new IllegalStateException(
                    "La persona no se encuentra activa"
            );
        }

        if (!"ESTUDIANTE".equals(persona.calidad())) {
            throw new IllegalStateException(
                    "La persona no tiene calidad de estudiante"
            );
        }

        if (persona.cuotaMensual() == null ||
                persona.cuotaMensual().signum() < 0) {

            throw new IllegalStateException(
                    "Valor de mensualidad invalido"
            );
        }

        return persona;
    }

    public BigDecimal consultarMensualidad(
            String identificador) {

        return consultarPersona(identificador)
                .cuotaMensual();
    }
}