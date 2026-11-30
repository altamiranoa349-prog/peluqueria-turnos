package ar.com.peluqueria.controller;

import ar.com.peluqueria.dto.FiltroTurnos;
import ar.com.peluqueria.dto.TurnoRequest;
import ar.com.peluqueria.model.EstadoTurno;
import ar.com.peluqueria.model.Turno;
import ar.com.peluqueria.service.DisponibilidadService;
import ar.com.peluqueria.service.TurnoService;
import spark.Request;

import static ar.com.peluqueria.security.AuthFilter.usuarioActual;
import static ar.com.peluqueria.util.JsonUtil.RESPUESTA;
import static ar.com.peluqueria.util.JsonUtil.leer;
import static spark.Spark.get;
import static spark.Spark.patch;
import static spark.Spark.post;

public class TurnoController {

    private final TurnoService turnos;
    private final DisponibilidadService disponibilidad;

    public TurnoController(TurnoService turnos, DisponibilidadService disponibilidad) {
        this.turnos = turnos;
        this.disponibilidad = disponibilidad;
    }

    public void registrarRutas() {
        // GET /api/turnos?desde=2026-12-01&hasta=2026-12-31&peluqueroId=1&estado=PENDIENTE&q=juan
        get("/api/turnos", (req, res) -> turnos.listar(usuarioActual(req), filtro(req)), RESPUESTA);

        get("/api/turnos/:id", (req, res) -> turnos.obtener(usuarioActual(req), Parametros.id(req)), RESPUESTA);

        post("/api/turnos", (req, res) -> {
            Turno creado = turnos.crear(usuarioActual(req), leer(req.body(), TurnoRequest.class));
            res.status(201);
            res.header("Location", "/api/turnos/" + creado.id());
            return creado;
        }, RESPUESTA);

        patch("/api/turnos/:id/cancelar", (req, res) ->
                turnos.cancelar(usuarioActual(req), Parametros.id(req)), RESPUESTA);

        patch("/api/turnos/:id/completar", (req, res) ->
                turnos.completar(usuarioActual(req), Parametros.id(req)), RESPUESTA);

        // GET /api/disponibilidad?peluqueroId=1&servicioId=2&fecha=2026-12-08
        get("/api/disponibilidad", (req, res) -> disponibilidad.consultar(
                Parametros.enteroRequerido(req, "peluqueroId"),
                Parametros.enteroRequerido(req, "servicioId"),
                Parametros.fechaRequerida(req, "fecha")), RESPUESTA);
    }

    private static FiltroTurnos filtro(Request req) {
        return new FiltroTurnos(
                Parametros.fecha(req, "desde"),
                Parametros.fecha(req, "hasta"),
                Parametros.entero(req, "peluqueroId"),
                Parametros.entero(req, "clienteId"),
                Parametros.enumeracion(req, "estado", EstadoTurno.class),
                Parametros.texto(req, "q"));
    }
}
