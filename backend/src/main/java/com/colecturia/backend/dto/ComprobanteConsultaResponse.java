package com.colecturia.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Mantiene los campos de la consulta anterior y agrega estado y URL de verificacion. */
public record ComprobanteConsultaResponse(UUID cobroId, UUID codigoQr, String carnet, String nombrePersona,
        String medioPago, BigDecimal total, LocalDateTime fechaCobro,
        List<ComprobanteResponse.DetalleComprobante> detalles, String estado, LocalDateTime anulado,
        String urlVerificacion) {
    public static ComprobanteConsultaResponse desde(ComprobanteResponse original, LocalDateTime anulado, String url) {
        return new ComprobanteConsultaResponse(original.getCobroId(), original.getCodigoQr(), original.getCarnet(),
                original.getNombrePersona(), original.getMedioPago(), original.getTotal(), original.getFechaCobro(),
                List.copyOf(original.getDetalles()), anulado == null ? "VALIDO" : "ANULADO", anulado, url);
    }
}
