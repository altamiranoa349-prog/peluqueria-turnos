package ar.com.peluqueria.controller;

import ar.com.peluqueria.dto.PeluqueroRequest;
import ar.com.peluqueria.model.Peluquero;
import ar.com.peluqueria.service.PeluqueroService;

import java.util.Map;

import static ar.com.peluqueria.security.AuthFilter.usuarioActual;
import static ar.com.peluqueria.util.JsonUtil.RESPUESTA;
import static ar.com.peluqueria.util.JsonUtil.leer;
import static spark.Spark.delete;
import static spark.Spark.get;
import static spark.Spark.post;
import static spark.Spark.put;

public class PeluqueroController {

    private final PeluqueroService peluqueros;

    public PeluqueroController(PeluqueroService peluqueros) {
        this.peluqueros = peluqueros;
    }

    public void registrarRutas() {
        get("/api/peluqueros", (req, res) -> peluqueros.listar(usuarioActual(req)), RESPUESTA);

        get("/api/peluqueros/:id", (req, res) -> peluqueros.obtener(Parametros.id(req)), RESPUESTA);

        post("/api/peluqueros", (req, res) -> {
            Peluquero creado = peluqueros.crear(usuarioActual(req), leer(req.body(), PeluqueroRequest.class));
            res.status(201);
            res.header("Location", "/api/peluqueros/" + creado.id());
            return creado;
        }, RESPUESTA);

        put("/api/peluqueros/:id", (req, res) -> peluqueros.actualizar(
                usuarioActual(req), Parametros.id(req), leer(req.body(), PeluqueroRequest.class)), RESPUESTA);

        delete("/api/peluqueros/:id", (req, res) -> {
            peluqueros.eliminar(usuarioActual(req), Parametros.id(req));
            return Map.of("mensaje", "Peluquero eliminado.");
        }, RESPUESTA);
    }
}
