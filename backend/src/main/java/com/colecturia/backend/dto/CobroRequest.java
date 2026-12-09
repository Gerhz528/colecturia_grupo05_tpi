package com.colecturia.backend.dto;

import java.util.List;
import java.util.UUID;

public class CobroRequest {
    private UUID personaId;
    private UUID turnoCajaId;
    private String medioPago; // EFECTIVO, CHEQUE, TARJETA
    private String referenciaPago; // obligatorio si es cheque o tarjeta
    private List<UUID> obligacionesIds;
    private String idempotencyKey;

    // Getters y setters
    public UUID getPersonaId() { return personaId; }
    public void setPersonaId(UUID personaId) { this.personaId = personaId; }
    public UUID getTurnoCajaId() { return turnoCajaId; }
    public void setTurnoCajaId(UUID turnoCajaId) { this.turnoCajaId = turnoCajaId; }
    public String getMedioPago() { return medioPago; }
    public void setMedioPago(String medioPago) { this.medioPago = medioPago; }
    public String getReferenciaPago() { return referenciaPago; }
    public void setReferenciaPago(String referenciaPago) { this.referenciaPago = referenciaPago; }
    public List<UUID> getObligacionesIds() { return obligacionesIds; }
    public void setObligacionesIds(List<UUID> obligacionesIds) { this.obligacionesIds = obligacionesIds; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}