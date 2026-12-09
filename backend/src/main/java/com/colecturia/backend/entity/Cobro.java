package com.colecturia.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "cobro")
public class Cobro {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true)
    private UUID codigoQr = UUID.randomUUID();

    @ManyToOne
    @JoinColumn(name = "persona_id")
    private Persona persona;

    @ManyToOne
    @JoinColumn(name = "turno_caja_id")
    private TurnoCaja turnoCaja;

    @Column(nullable = false)
    private String medioPago; // EFECTIVO, CHEQUE, TARJETA

    private String referenciaPago;

    @Column(nullable = false)
    private BigDecimal total;

    private LocalDateTime fechaCobro = LocalDateTime.now();

    private LocalDateTime anulado;

    @OneToMany(mappedBy = "cobro", cascade = CascadeType.ALL)
    private List<DetalleCobro> detalles;

    // Getters y setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getCodigoQr() { return codigoQr; }
    public void setCodigoQr(UUID codigoQr) { this.codigoQr = codigoQr; }
    public Persona getPersona() { return persona; }
    public void setPersona(Persona persona) { this.persona = persona; }
    public TurnoCaja getTurnoCaja() { return turnoCaja; }
    public void setTurnoCaja(TurnoCaja turnoCaja) { this.turnoCaja = turnoCaja; }
    public String getMedioPago() { return medioPago; }
    public void setMedioPago(String medioPago) { this.medioPago = medioPago; }
    public String getReferenciaPago() { return referenciaPago; }
    public void setReferenciaPago(String referenciaPago) { this.referenciaPago = referenciaPago; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public LocalDateTime getFechaCobro() { return fechaCobro; }
    public void setFechaCobro(LocalDateTime fechaCobro) { this.fechaCobro = fechaCobro; }
    public LocalDateTime getAnulado() { return anulado; }
    public void setAnulado(LocalDateTime anulado) { this.anulado = anulado; }
    public List<DetalleCobro> getDetalles() { return detalles; }
    public void setDetalles(List<DetalleCobro> detalles) { this.detalles = detalles; }
}
