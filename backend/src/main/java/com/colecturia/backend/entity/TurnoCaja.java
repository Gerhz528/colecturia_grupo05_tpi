package com.colecturia.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.math.BigDecimal;

@Entity
@Table(name = "turno_caja")
public class TurnoCaja {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String caja;

    @Column(nullable = false)
    private LocalDate fecha;

    private String estado = "ABIERTO";

    @ManyToOne
    @JoinColumn(name = "abierto_por")
    private Usuario abiertoPor;

    private LocalDateTime cerradoEn;

    @Column(precision = 14, scale = 2)
    private BigDecimal efectivoContado;

    @Column(length = 1000)
    private String observacionCierre;

    // Getters y setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getCaja() { return caja; }
    public void setCaja(String caja) { this.caja = caja; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public Usuario getAbiertoPor() { return abiertoPor; }
    public void setAbiertoPor(Usuario abiertoPor) { this.abiertoPor = abiertoPor; }
    public LocalDateTime getCerradoEn() { return cerradoEn; }
    public void setCerradoEn(LocalDateTime cerradoEn) { this.cerradoEn = cerradoEn; }
    public BigDecimal getEfectivoContado() { return efectivoContado; }
    public void setEfectivoContado(BigDecimal efectivoContado) { this.efectivoContado = efectivoContado; }
    public String getObservacionCierre() { return observacionCierre; }
    public void setObservacionCierre(String observacionCierre) { this.observacionCierre = observacionCierre; }
}
