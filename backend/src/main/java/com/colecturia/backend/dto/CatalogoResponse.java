package com.colecturia.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Contrato de lectura: expone datos almacenados, sin serializar entidades JPA. */
public final class CatalogoResponse {
    private CatalogoResponse() {}

    public record Arancel(UUID arancelId, String nombre, String descripcion, Boolean activo) {}

    public record Tarifa(UUID tarifaId, String calidad, BigDecimal monto, LocalDate vigenteDesde,
            LocalDate vigenteHasta, String vigencia) {}

    public record PaginaAranceles(List<Arancel> items, int pagina, int tamanio,
            long totalElementos, int totalPaginas) {}

    public record PaginaTarifas(Arancel arancel, LocalDate fechaConsulta, List<Tarifa> items,
            int pagina, int tamanio, long totalElementos, int totalPaginas) {}
}
