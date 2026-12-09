package com.colecturia.backend.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class ComprobanteResponse {
    private UUID cobroId;
    private UUID codigoQr;
    private String carnet;
    private String nombrePersona;
    private String medioPago;
    private BigDecimal total;
    private LocalDateTime fechaCobro;
    private List<DetalleComprobante> detalles;

    // Getters y setters
    public UUID getCobroId() { return cobroId; }
    public void setCobroId(UUID cobroId) { this.cobroId = cobroId; }
    public UUID getCodigoQr() { return codigoQr; }
    public void setCodigoQr(UUID codigoQr) { this.codigoQr = codigoQr; }
    public String getCarnet() { return carnet; }
    public void setCarnet(String carnet) { this.carnet = carnet; }
    public String getNombrePersona() { return nombrePersona; }
    public void setNombrePersona(String nombrePersona) { this.nombrePersona = nombrePersona; }
    public String getMedioPago() { return medioPago; }
    public void setMedioPago(String medioPago) { this.medioPago = medioPago; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public LocalDateTime getFechaCobro() { return fechaCobro; }
    public void setFechaCobro(LocalDateTime fechaCobro) { this.fechaCobro = fechaCobro; }
    public List<DetalleComprobante> getDetalles() { return detalles; }
    public void setDetalles(List<DetalleComprobante> detalles) { this.detalles = detalles; }

    public static class DetalleComprobante {
        private String arancel;
        private BigDecimal monto;

        @JsonCreator
        public DetalleComprobante(@JsonProperty("arancel") String arancel, @JsonProperty("monto") BigDecimal monto) {
            this.arancel = arancel;
            this.monto = monto;
        }
        public String getArancel() { return arancel; }
        public BigDecimal getMonto() { return monto; }
    }
}
