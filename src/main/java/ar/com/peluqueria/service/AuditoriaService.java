package ar.com.peluqueria.service;

import ar.com.peluqueria.dto.FiltroAuditoria;
import ar.com.peluqueria.model.Auditoria;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.repository.AuditoriaRepository;
import ar.com.peluqueria.security.Permisos;
import ar.com.peluqueria.security.SesionUsuario;
import ar.com.peluqueria.util.JsonUtil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registra quién hizo qué y cuándo. Se llama desde los demás servicios,
 * dentro de la misma transacción que la operación: si la operación falla, no queda registro falso.
 */
public class AuditoriaService {

    private final AuditoriaRepository repositorio;

    public AuditoriaService(AuditoriaRepository repositorio) {
        this.repositorio = repositorio;
    }

    public void registrar(SesionUsuario actor, String accion, String entidad, Integer entidadId,
                          Map<String, Object> detalle) {
        repositorio.insertar(
                actor == null ? null : actor.usuarioId(),
                accion,
                entidad,
                entidadId,
                detalle == null ? null : JsonUtil.aJson(detalle));
    }

    public List<Auditoria> listar(SesionUsuario actor, FiltroAuditoria filtro) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        return repositorio.listar(filtro);
    }

    /** Arma el detalle a partir de pares clave/valor: datos("email", x, "rol", y). Admite valores null. */
    public static Map<String, Object> datos(Object... clavesYValores) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        for (int i = 0; i + 1 < clavesYValores.length; i += 2) {
            mapa.put(String.valueOf(clavesYValores[i]), clavesYValores[i + 1]);
        }
        return mapa;
    }
}
