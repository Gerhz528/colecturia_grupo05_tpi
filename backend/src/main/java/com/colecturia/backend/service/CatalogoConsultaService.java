package com.colecturia.backend.service;

import com.colecturia.backend.dto.CatalogoResponse;
import com.colecturia.backend.entity.Arancel;
import com.colecturia.backend.entity.Tarifa;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.repository.ArancelRepository;
import com.colecturia.backend.repository.TarifaRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogoConsultaService {
    private static final ZoneId ZONA = ZoneId.of("America/El_Salvador");
    private final ArancelRepository aranceles;
    private final TarifaRepository tarifas;
    private final AccesoCajaService acceso;

    public CatalogoConsultaService(ArancelRepository aranceles, TarifaRepository tarifas, AccesoCajaService acceso) {
        this.aranceles = aranceles;
        this.tarifas = tarifas;
        this.acceso = acceso;
    }

    @Transactional(readOnly = true)
    public CatalogoResponse.PaginaAranceles listarAranceles(String busqueda, String estado,
            int pagina, int tamanio, Jwt token) {
        acceso.exigirColector(token);
        validarPagina(pagina, tamanio);
        String texto = busqueda == null ? "" : busqueda.trim();
        if (texto.length() > 100) {
            throw CobroException.invalid("busqueda", "La busqueda admite hasta 100 caracteres.");
        }
        String filtro = estado == null ? "TODOS" : estado.trim().toUpperCase(Locale.ROOT);
        Boolean activo = switch (filtro) {
            case "TODOS" -> null;
            case "ACTIVOS" -> true;
            case "INACTIVOS" -> false;
            default -> throw CobroException.invalid("estado", "Usa TODOS, ACTIVOS o INACTIVOS.");
        };
        var solicitud = PageRequest.of(pagina, tamanio,
                Sort.by(Sort.Order.asc("nombre").ignoreCase(), Sort.Order.asc("id")));
        var resultado = activo == null ? aranceles.findByNombreContainingIgnoreCase(texto, solicitud)
                : aranceles.findByNombreContainingIgnoreCaseAndActivo(texto, activo, solicitud);
        return new CatalogoResponse.PaginaAranceles(resultado.getContent().stream().map(this::arancel).toList(),
                pagina, tamanio, resultado.getTotalElements(), resultado.getTotalPages());
    }

    @Transactional(readOnly = true)
    public CatalogoResponse.PaginaTarifas listarTarifas(UUID arancelId, LocalDate fecha,
            int pagina, int tamanio, Jwt token) {
        acceso.exigirColector(token);
        validarPagina(pagina, tamanio);
        Arancel concepto = aranceles.findById(arancelId)
                .orElseThrow(() -> CobroException.notFound("Arancel no encontrado."));
        LocalDate fechaConsulta = fecha == null ? LocalDate.now(ZONA) : fecha;
        var resultado = tarifas.findByArancelId(arancelId,
                PageRequest.of(pagina, tamanio, Sort.by(Sort.Order.desc("vigenteDesde"), Sort.Order.asc("id"))));
        return new CatalogoResponse.PaginaTarifas(arancel(concepto), fechaConsulta,
                resultado.getContent().stream().map(t -> tarifa(t, fechaConsulta)).toList(),
                pagina, tamanio, resultado.getTotalElements(), resultado.getTotalPages());
    }

    private CatalogoResponse.Arancel arancel(Arancel valor) {
        return new CatalogoResponse.Arancel(valor.getId(), valor.getNombre(), valor.getDescripcion(), valor.getActivo());
    }

    private CatalogoResponse.Tarifa tarifa(Tarifa valor, LocalDate fecha) {
        LocalDate desde = valor.getVigenteDesde(), hasta = valor.getVigenteHasta();
        String vigencia;
        if (desde == null || (hasta != null && hasta.isBefore(desde))) vigencia = "INCONSISTENTE";
        else if (fecha.isBefore(desde)) vigencia = "FUTURA";
        else if (hasta != null && fecha.isAfter(hasta)) vigencia = "VENCIDA";
        else vigencia = "VIGENTE";
        return new CatalogoResponse.Tarifa(valor.getId(), valor.getCalidad(), valor.getMonto(), desde, hasta, vigencia);
    }

    private void validarPagina(int pagina, int tamanio) {
        if (pagina < 0 || pagina > 10000 || tamanio < 1 || tamanio > 50) {
            throw CobroException.invalid("paginacion", "Usa una pagina entre 0 y 10000 y entre 1 y 50 resultados.");
        }
    }


}
