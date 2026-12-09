package com.colecturia.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "detalle_cobro")
public class DetalleCobro {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "cobro_id")
    private Cobro cobro;

    @ManyToOne
    @JoinColumn(name = "obligacion_id")
    private Obligacion obligacion;

    @Column(nullable = false)
    private BigDecimal monto;

    private Boolean vigente = true;

    // Getters y setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Cobro getCobro() { return cobro; }
    public void setCobro(Cobro cobro) { this.cobro = cobro; }
    public Obligacion getObligacion() { return obligacion; }
    public void setObligacion(Obligacion obligacion) { this.obligacion = obligacion; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public Boolean getVigente() { return vigente; }
    public void setVigente(Boolean vigente) { this.vigente = vigente; }
}