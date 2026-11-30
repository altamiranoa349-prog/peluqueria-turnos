package ar.com.peluqueria.controller;

import ar.com.peluqueria.dto.FiltroAuditoria;
import ar.com.peluqueria.service.AuditoriaService;

import java.util.Locale;

import static ar.com.peluqueria.security.AuthFilter.usuarioActual;
import static ar.com.peluqueria.util.JsonUtil.RESPUESTA;
import static spark.Spark.get;

public class AuditoriaController {

    private static final int LIMITE_POR_DEFECTO = 200;
    private static final int LIMITE_MAXIMO = 1000;

    private final AuditoriaService auditoria;

    public AuditoriaController(AuditoriaService auditoria) {
        this.auditoria = auditoria;
    }

    public void registrarRutas() {
        // GET /api/auditoria?entidad=TURNO&accion=CANCELAR&usuarioId=4&desde=2026-11-01&hasta=2026-11-30&limite=50
        get("/api/auditoria", (req, res) -> {
            Integer limite = Parametros.entero(req, "limite");
            String entidad = Parametros.texto(req, "entidad");
            String accion = Parametros.texto(req, "accion");
            FiltroAuditoria filtro = new FiltroAuditoria(
                    entidad == null ? null : entidad.toUpperCase(Locale.ROOT),
                    accion == null ? null : accion.toUpperCase(Locale.ROOT),
                    Parametros.entero(req, "usuarioId"),
                    Parametros.fecha(req, "desde"),
                    Parametros.fecha(req, "hasta"),
                    limite == null ? LIMITE_POR_DEFECTO : Math.max(1, Math.min(limite, LIMITE_MAXIMO)));
            return auditoria.listar(usuarioActual(req), filtro);
        }, RESPUESTA);
    }
}
