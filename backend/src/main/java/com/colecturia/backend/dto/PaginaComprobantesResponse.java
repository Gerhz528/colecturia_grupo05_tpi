package com.colecturia.backend.dto;

import java.util.List;

public record PaginaComprobantesResponse(List<ComprobanteConsultaResponse> items, int pagina,
        int tamanio, long totalElementos, int totalPaginas) {}
