package com.colecturia.backend.service;

import com.colecturia.backend.dto.ComprobanteConsultaResponse;
import com.colecturia.backend.dto.ComprobanteResponse;
import com.colecturia.backend.dto.PaginaComprobantesResponse;
import com.colecturia.backend.entity.Cobro;
import com.colecturia.backend.exception.CobroException;
import com.colecturia.backend.repository.CobroRepository;
import com.colecturia.backend.repository.UsuarioRepository;
import java.net.URI;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class ComprobanteService {
    private final CobroRepository cobros;
    private final UsuarioRepository usuarios;
    private final IdentidadOperacionService identidades;
    private final CobroService consultaAnterior;
    private final AuditoriaCajaService auditoria;
    private final ComprobantePdfService pdf;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final String baseUrl;

    public ComprobanteService(CobroRepository cobros, UsuarioRepository usuarios, IdentidadOperacionService identidades,
            CobroService consultaAnterior, AuditoriaCajaService auditoria, ComprobantePdfService pdf,
            JdbcTemplate jdbc, ObjectMapper json,
            @Value("${colecturia.comprobantes.verificacion-base-url:http://localhost:8081/api/v1/public/qr}") String baseUrl) {
        this.cobros = cobros;
        this.usuarios = usuarios;
        this.identidades = identidades;
        this.consultaAnterior = consultaAnterior;
        this.auditoria = auditoria;
        this.pdf = pdf;
        this.jdbc = jdbc;
        this.json = json;
        URI uri = URI.create(baseUrl);
        if (baseUrl.length() > 512 || !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                || uri.getHost() == null
                || uri.getQuery() != null || uri.getFragment() != null || uri.getUserInfo() != null) {
            throw new IllegalArgumentException(
                    "QR_PUBLIC_BASE_URL debe ser una URL HTTP(S) absoluta, sin credenciales, query ni fragmento");
        }
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public ComprobanteConsultaResponse consultar(UUID cobroId, Jwt token) {
        var actor = identidades.resolver(token);
        UUID usuarioId = actor.usuarioId();
        var asignados = actor.roles();
        if (!asignados.contains("COLECTOR") && !asignados.contains("COLECTOR_GENERAL")
                && !asignados.contains("ESTUDIANTE") && !asignados.contains("DOCENTE")) {
            throw CobroException.forbidden("Tu usuario no tiene permisos para consultar comprobantes.");
        }
        Cobro cobro = cobros.findById(cobroId)
                .orElseThrow(() -> CobroException.notFound("Comprobante no encontrado"));
        if (!asignados.contains("COLECTOR") && !asignados.contains("COLECTOR_GENERAL")) {
            var usuario = usuarios.findById(usuarioId)
                    .orElseThrow(() -> CobroException.forbidden("Usuario local no habilitado."));
            if (!Boolean.TRUE.equals(usuario.getActivo()) || usuario.getPersonaId() == null
                    || cobro.getPersona() == null || !usuario.getPersonaId().equals(cobro.getPersona().getId())) {
                throw CobroException.forbidden("Solo puedes consultar tus propios comprobantes.");
            }
        }
        return ComprobanteConsultaResponse.desde(datosOriginales(cobro), cobro.getAnulado(), url(cobro.getCodigoQr()));
    }

    @Transactional(readOnly = true)
    public PaginaComprobantesResponse listar(String carnet, int pagina, int tamanio, Jwt token) {
        var actor = identidades.resolver(token);
        if (pagina < 0 || pagina > 10000 || tamanio < 1 || tamanio > 50) {
            throw CobroException.invalid("paginacion", "Usa una pagina no negativa y entre 1 y 50 resultados.");
        }
        String codigo = carnet == null || carnet.isBlank() ? null : carnet.trim();
        if (codigo != null && codigo.length() > 20)
            throw CobroException.invalid("carnet", "El codigo admite hasta 20 caracteres.");
        var solicitud = PageRequest.of(pagina, tamanio, Sort.by(Sort.Direction.DESC, "fechaCobro", "id"));
        org.springframework.data.domain.Page<Cobro> registros;
        if (actor.esColector()) {
            registros = codigo == null ? cobros.findAll(solicitud)
                    : cobros.findByPersonaCarnetIgnoreCase(codigo, solicitud);
        } else if (actor.roles().contains("ESTUDIANTE") || actor.roles().contains("DOCENTE")) {
            var usuario = usuarios.findById(actor.usuarioId())
                    .orElseThrow(() -> CobroException.forbidden("Usuario local no habilitado."));
            if (!Boolean.TRUE.equals(usuario.getActivo()) || usuario.getPersonaId() == null) {
                throw CobroException.forbidden("Tu usuario no esta vinculado a una persona.");
            }
            // El miembro siempre queda limitado a su persona, independientemente del filtro
            // recibido.
            registros = cobros.findByPersonaId(usuario.getPersonaId(), solicitud);
            if (codigo != null)
                throw CobroException.invalid("carnet", "El historial personal no admite otro titular.");
        } else {
            throw CobroException.forbidden("Tu usuario no tiene permisos para consultar comprobantes.");
        }
        return new PaginaComprobantesResponse(registros.getContent().stream()
                .map(c -> ComprobanteConsultaResponse.desde(datosOriginales(c), c.getAnulado(), url(c.getCodigoQr())))
                .toList(),
                pagina, tamanio, registros.getTotalElements(), registros.getTotalPages());
    }

    @Transactional(readOnly = true)
    public byte[] descargar(UUID cobroId, Jwt token) {
        var comprobante = consultar(cobroId, token);
        if (comprobante.anulado() != null) {
            throw CobroException
                    .conflict("El comprobante esta anulado y no puede descargarse como comprobante valido.");
        }
        return pdf.generar(comprobante);
    }

    @Transactional
    public Map<String, Object> verificar(UUID qrUuid) {
        Cobro cobro = cobros.findByCodigoQr(qrUuid)
                .orElseThrow(() -> CobroException.notFound("Codigo QR no encontrado"));
        String estado = cobro.getAnulado() == null ? "VALIDO" : "ANULADO";
        auditoria.registrar(null, "CONSULTA_QR", "cobro", cobro.getId(),
                Map.of("qr", qrUuid.toString(), "estado", estado));
        if (cobro.getAnulado() != null) {
            // RN-06: nunca serializar aqui al titular, importes, motivo ni lineas del cobro
            // anulado.
            return Map.of("qr", qrUuid, "estado", estado, "anulado", fecha(cobro.getAnulado()));
        }
        ComprobanteResponse original = datosOriginales(cobro);
        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("cobro_id", original.getCobroId());
        resultado.put("qr", original.getCodigoQr());
        resultado.put("estado", estado);
        resultado.put("titular_codigo", original.getCarnet());
        resultado.put("emitido", fecha(original.getFechaCobro()));
        resultado.put("medio", original.getMedioPago());
        resultado.put("importe", original.getTotal());
        resultado.put("detalles", original.getDetalles().stream()
                .map(d -> Map.of("concepto", d.getArancel(), "monto", d.getMonto())).toList());
        return resultado;
    }

    private ComprobanteResponse datosOriginales(Cobro cobro) {
        List<String> snapshots = jdbc.queryForList("SELECT respuesta::text FROM solicitud_cobro WHERE cobro_id = ?",
                String.class, cobro.getId());
        if (snapshots.isEmpty()) {
            // Cobros historicos anteriores al bloque 2: conserva importes persistidos, sin
            // inventar una copia historica.
            return consultaAnterior.consultarComprobante(cobro.getId());
        }
        ComprobanteResponse original = json.readValue(snapshots.get(0), ComprobanteResponse.class);
        if (!cobro.getId().equals(original.getCobroId()) || !cobro.getCodigoQr().equals(original.getCodigoQr())) {
            throw new IllegalStateException("La copia del comprobante no coincide con el cobro");
        }
        return original;
    }

    private String url(UUID qr) {
        return baseUrl + "/" + qr;
    }

    private String fecha(java.time.LocalDateTime fecha) {
        return fecha.atZone(ZoneId.of("America/El_Salvador")).toOffsetDateTime().toString();
    }
}
