package com.colecturia.backend.service;

import com.colecturia.backend.dto.CatalogoResponse;
import com.colecturia.backend.entity.Arancel;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.repository.ArancelRepository;
import java.util.UUID;
import java.util.Map;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.colecturia.backend.entity.Tarifa;
import com.colecturia.backend.repository.TarifaRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Set;

@Service
public class CatalogoAdministracionService {

    private final ArancelRepository aranceles;
    private final TarifaRepository tarifas;
    private final AccesoCajaService acceso;
    private final AuditoriaCajaService auditoria;


    public CatalogoAdministracionService(
            ArancelRepository aranceles,
            TarifaRepository tarifas,
            AccesoCajaService acceso,
            AuditoriaCajaService auditoria) {

        this.aranceles = aranceles;
        this.tarifas = tarifas;
        this.acceso = acceso;
        this.auditoria = auditoria;
    }


    @Transactional
    public CatalogoResponse.Arancel crear(String nombre, String descripcion, Jwt token) {
        var operadorId = acceso.exigirColectorGeneral(token);
        String nombreLimpio = nombre == null ? "" : nombre.strip();

        if (nombreLimpio.isEmpty() || nombreLimpio.length() > 100) {
            throw CobroException.invalid(
                    "nombre", "El nombre debe tener entre 1 y 100 caracteres."
            );
        }

        Arancel arancel = new Arancel();
        arancel.setNombre(nombreLimpio);
        arancel.setDescripcion(descripcion == null ? null : descripcion.strip());
        arancel.setActivo(true);

        Arancel guardado = aranceles.save(arancel);
        auditoria.registrar(operadorId, "CREAR_ARANCEL", "arancel",
                guardado.getId(), Map.of("nombre", guardado.getNombre()));

        return new CatalogoResponse.Arancel(guardado.getId(), guardado.getNombre(),
                guardado.getDescripcion(), guardado.getActivo());
    }

    @Transactional
    public CatalogoResponse.Arancel cambiarEstado(UUID arancelId, Boolean activo, Jwt token) {
        var operadorId = acceso.exigirColectorGeneral(token);

        if (activo == null) {
            throw CobroException.invalid("activo", "Indica si el arancel debe estar activo.");
        }

        Arancel arancel = aranceles.buscarParaActualizar(arancelId)
                .orElseThrow(() -> CobroException.notFound("Arancel no encontrado."));

        if (!activo.equals(arancel.getActivo())) {
            arancel.setActivo(activo);
            String accion = activo ? "ACTIVAR_ARANCEL" : "DESACTIVAR_ARANCEL";
            auditoria.registrar(operadorId, accion, "arancel", arancelId,
                    Map.of("activo", activo));
        }

        return new CatalogoResponse.Arancel(arancel.getId(), arancel.getNombre(),
                arancel.getDescripcion(), arancel.getActivo());
    }


    @Transactional
    public CatalogoResponse.Tarifa crearTarifa(
            UUID arancelId,
            String calidad,
            BigDecimal monto,
            LocalDate vigenteDesde,
            LocalDate vigenteHasta,
            Jwt token) {

        var operadorId = acceso.exigirColectorGeneral(token);

        LocalDate hoy = LocalDate.now(
                ZoneId.of("America/El_Salvador")
        );

        String calidadLimpia = calidad == null
                ? ""
                : calidad.strip().toUpperCase(Locale.ROOT);

        Set<String> calidadesPermitidas = Set.of(
                "ESTUDIANTE",
                "DOCENTE",
                "EMPLEADO",
                "AUTORIDAD"
        );

        if (!calidadesPermitidas.contains(calidadLimpia)) {
            throw CobroException.invalid(
                    "calidad",
                    "La calidad institucional no es válida."
            );
        }

        if (monto == null
                || monto.signum() <= 0
                || monto.stripTrailingZeros().scale() > 2
                || monto.compareTo(new BigDecimal("99999999.99")) > 0) {

            throw CobroException.invalid(
                    "monto",
                    "El monto debe ser positivo, válido y tener como máximo dos decimales."
            );
        }

        if (vigenteDesde == null || vigenteDesde.isBefore(hoy)) {
            throw CobroException.invalid(
                    "vigenteDesde",
                    "La fecha de inicio no puede ser anterior a hoy."
            );
        }

        if (vigenteHasta != null
                && vigenteHasta.isBefore(vigenteDesde)) {

            throw CobroException.invalid(
                    "vigenteHasta",
                    "La fecha final no puede ser anterior a la inicial."
            );
        }

        Arancel arancel = aranceles.buscarParaActualizar(arancelId)
                .orElseThrow(() ->
                        CobroException.notFound("Arancel no encontrado.")
                );

        if (!Boolean.TRUE.equals(arancel.getActivo())) {
            throw CobroException.conflict(
                    "No se pueden crear tarifas para un arancel inactivo."
            );
        }

        var ultimaTarifa =
                tarifas.findFirstByArancelIdAndCalidadOrderByVigenteDesdeDesc(
                        arancelId,
                        calidadLimpia
                );

        if (ultimaTarifa.isPresent()) {

            Tarifa anterior = ultimaTarifa.get();

            if (!vigenteDesde.isAfter(anterior.getVigenteDesde())) {
                throw CobroException.conflict(
                        "La nueva tarifa debe comenzar después de la última tarifa registrada."
                );
            }

            if (anterior.getVigenteHasta() == null
                    || !anterior.getVigenteHasta().isBefore(vigenteDesde)) {

                anterior.setVigenteHasta(vigenteDesde.minusDays(1));
                tarifas.save(anterior);
            }
        }

        Tarifa tarifa = new Tarifa();

        tarifa.setArancel(arancel);
        tarifa.setCalidad(calidadLimpia);
        tarifa.setMonto(monto.setScale(2));
        tarifa.setVigenteDesde(vigenteDesde);
        tarifa.setVigenteHasta(vigenteHasta);

        Tarifa guardada = tarifas.save(tarifa);

        auditoria.registrar(
                operadorId,
                "CREAR_TARIFA",
                "tarifa",
                guardada.getId(),
                Map.of(
                        "arancelId", arancelId,
                        "calidad", calidadLimpia,
                        "monto", guardada.getMonto(),
                        "vigenteDesde", vigenteDesde.toString()
                )
        );

        String vigencia = vigenteDesde.isAfter(hoy)
                ? "FUTURA"
                : "VIGENTE";

        return new CatalogoResponse.Tarifa(
                guardada.getId(),
                guardada.getCalidad(),
                guardada.getMonto(),
                guardada.getVigenteDesde(),
                guardada.getVigenteHasta(),
                vigencia
        );
    }

//NUEVO
    @Transactional
    public CatalogoResponse.Arancel editarArancel(
            UUID arancelId,
            String nombre,
            String descripcion,
            Jwt token) {

        var operadorId = acceso.exigirColectorGeneral(token);

        String nombreLimpio = nombre == null
                ? ""
                : nombre.strip();

        if (nombreLimpio.isEmpty() || nombreLimpio.length() > 100) {
            throw CobroException.invalid(
                    "nombre",
                    "El nombre debe tener entre 1 y 100 caracteres."
            );
        }

        Arancel arancel = aranceles.buscarParaActualizar(arancelId)
                .orElseThrow(() ->
                        CobroException.notFound("Arancel no encontrado.")
                );

        String nombreAnterior = arancel.getNombre();

        arancel.setNombre(nombreLimpio);
        arancel.setDescripcion(
                descripcion == null ? null : descripcion.strip()
        );

        Arancel guardado = aranceles.save(arancel);

        auditoria.registrar(
                operadorId,
                "EDITAR_ARANCEL",
                "arancel",
                arancelId,
                Map.of(
                        "nombreAnterior", nombreAnterior,
                        "nombreNuevo", guardado.getNombre()
                )
        );

        return new CatalogoResponse.Arancel(
                guardado.getId(),
                guardado.getNombre(),
                guardado.getDescripcion(),
                guardado.getActivo()
        );
    }



}