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

@Service
public class CatalogoAdministracionService {

    private final ArancelRepository aranceles;
    private final AccesoCajaService acceso;
    private final AuditoriaCajaService auditoria;

    public CatalogoAdministracionService(ArancelRepository aranceles,
                                         AccesoCajaService acceso, AuditoriaCajaService auditoria) {
        this.aranceles = aranceles;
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


}