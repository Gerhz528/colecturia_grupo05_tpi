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
                    "Persona no encontrada"
            );
        }

        if (!codigo.equals(persona.identificador())
                && !codigo.equalsIgnoreCase(persona.carnet())) {
            throw new IllegalStateException(
                    "El identificador recibido no coincide"
            );
        }

        if (!persona.activo()) {
            throw new IllegalStateException(
                    "La persona se encuentra inactiva"
            );
        }

        return persona;
    }

    public BigDecimal consultarMensualidad(
            String identificador) {

        PersonaExternaDto persona =
                consultarPersona(identificador);

        if (!"ESTUDIANTE".equals(persona.calidad())) {
            throw new IllegalStateException(
                    "La persona no tiene calidad de estudiante"
            );
        }

        BigDecimal mensualidad = persona.mensualidad();

        if (mensualidad == null ||
                mensualidad.signum() < 0) {

            throw new IllegalStateException(
                    "Valor de mensualidad invalido"
            );
        }

        return mensualidad;
    }
}