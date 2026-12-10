package com.colecturia.backend.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class EstadoCuentaResponse {
    private UUID personaId;
    private String carnet;
    private String nombre;
    private String calidad;
    private Boolean activo;
    private List<ObligacionDto> obligacionesPendientes;
    private BigDecimal totalDeuda;
    private boolean solvente;

    // Getters y setters
    public UUID getPersonaId() { return personaId; }
    public void setPersonaId(UUID personaId) { this.personaId = personaId; }
    public String getCarnet() { return carnet; }
    public void setCarnet(String carnet) { this.carnet = carnet; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCalidad() { return calidad; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }
    public void setCalidad(String calidad) { this.calidad = calidad; }
    public List<ObligacionDto> getObligacionesPendientes() { return obligacionesPendientes; }
    public void setObligacionesPendientes(List<ObligacionDto> obligacionesPendientes) { this.obligacionesPendientes = obligacionesPendientes; }
    public BigDecimal getTotalDeuda() { return totalDeuda; }
    public void setTotalDeuda(BigDecimal totalDeuda) { this.totalDeuda = totalDeuda; }
    public boolean isSolvente() { return solvente; }
    public void setSolvente(boolean solvente) { this.solvente = solvente; }
}
