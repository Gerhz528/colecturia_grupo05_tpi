package com.colecturia.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "obligacion")
public class Obligacion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "persona_id")
    private Persona persona;

    @ManyToOne
    @JoinColumn(name = "arancel_id")
    private Arancel arancel;

    @ManyToOne
    @JoinColumn(name = "tarifa_id")
    private Tarifa tarifa;

    @ManyToOne
    @JoinColumn(name = "ciclo_id")
    private CicloAcademico ciclo;

    @Column(nullable = false)
    private BigDecimal monto;

    private String estado = "PENDIENTE"; // PENDIENTE, PAGADA, ANULADA

    private LocalDateTime fechaEmision = LocalDateTime.now();
    private LocalDate fechaVencimiento;
    private String referenciaOrigen;
    private Integer unidades = 1;

    // Getters y setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Persona getPersona() { return persona; }
    public void setPersona(Persona persona) { this.persona = persona; }
    public Arancel getArancel() { return arancel; }
    public void setArancel(Arancel arancel) { this.arancel = arancel; }
    public Tarifa getTarifa() { return tarifa; }
    public void setTarifa(Tarifa tarifa) { this.tarifa = tarifa; }
    public CicloAcademico getCiclo() { return ciclo; }
    public void setCiclo(CicloAcademico ciclo) { this.ciclo = ciclo; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public LocalDateTime getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(LocalDateTime fechaEmision) { this.fechaEmision = fechaEmision; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public void setFechaVencimiento(LocalDate fechaVencimiento) { this.fechaVencimiento = fechaVencimiento; }
    public String getReferenciaOrigen() { return referenciaOrigen; }
    public void setReferenciaOrigen(String referenciaOrigen) { this.referenciaOrigen = referenciaOrigen; }
    public Integer getUnidades() { return unidades; }
    public void setUnidades(Integer unidades) { this.unidades = unidades; }
}