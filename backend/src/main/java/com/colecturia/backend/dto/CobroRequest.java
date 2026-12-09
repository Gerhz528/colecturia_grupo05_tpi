package com.colecturia.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class CobroRequest {
    @NotNull(message = "La persona es obligatoria")
    private UUID personaId;
    @NotNull(message = "El turno de caja es obligatorio")
    private UUID turnoCajaId;
    @NotBlank(message = "El medio de pago es obligatorio")
    @Pattern(regexp = "EFECTIVO|CHEQUE|TARJETA", message = "Usa EFECTIVO, CHEQUE o TARJETA")
    private String medioPago; // EFECTIVO, CHEQUE, TARJETA
    @Size(max = 200, message = "La referencia admite como maximo 200 caracteres")
    private String referenciaPago; // obligatorio si es cheque o tarjeta
    @NotEmpty(message = "Selecciona al menos una obligacion")
    private List<@NotNull(message = "El identificador de obligacion no puede estar vacio") UUID> obligacionesIds;
    @NotNull(message = "El importe es obligatorio")
    @DecimalMin(value = "0.01", message = "El importe debe ser mayor que cero")
    @Digits(integer = 8, fraction = 2, message = "El importe admite hasta 8 enteros y 2 decimales")
    private BigDecimal importe;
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
    public BigDecimal getImporte() { return importe; }
    public void setImporte(BigDecimal importe) { this.importe = importe; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
