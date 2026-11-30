package ar.com.peluqueria.controller;

import ar.com.peluqueria.dto.ServicioRequest;
import ar.com.peluqueria.model.Servicio;
import ar.com.peluqueria.service.ServicioService;

import java.util.Map;

import static ar.com.peluqueria.security.AuthFilter.usuarioActual;
import static ar.com.peluqueria.util.JsonUtil.RESPUESTA;
import static ar.com.peluqueria.util.JsonUtil.leer;
import static spark.Spark.delete;
import static spark.Spark.get;
import static spark.Spark.post;
import static spark.Spark.put;

public class ServicioController {

    private final ServicioService servicios;

    public ServicioController(ServicioService servicios) {
        this.servicios = servicios;
    }

    public void registrarRutas() {
        // GET /api/servicios?incluirInactivos=true (lo de inactivos solo aplica al ADMIN)
        get("/api/servicios", (req, res) -> servicios.listar(
                usuarioActual(req), Parametros.booleano(req, "incluirInactivos")), RESPUESTA);

        get("/api/servicios/:id", (req, res) -> servicios.obtener(Parametros.id(req)), RESPUESTA);

        post("/api/servicios", (req, res) -> {
            Servicio creado = servicios.crear(usuarioActual(req), leer(req.body(), ServicioRequest.class));
            res.status(201);
            res.header("Location", "/api/servicios/" + creado.id());
            return creado;
        }, RESPUESTA);

        put("/api/servicios/:id", (req, res) -> servicios.actualizar(
                usuarioActual(req), Parametros.id(req), leer(req.body(), ServicioRequest.class)), RESPUESTA);

        delete("/api/servicios/:id", (req, res) -> {
            servicios.eliminar(usuarioActual(req), Parametros.id(req));
            return Map.of("mensaje", "Servicio eliminado.");
        }, RESPUESTA);
    }
}
