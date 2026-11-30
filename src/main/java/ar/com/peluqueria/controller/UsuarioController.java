package ar.com.peluqueria.controller;

import ar.com.peluqueria.dto.UsuarioRequest;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.model.Usuario;
import ar.com.peluqueria.service.UsuarioService;

import static ar.com.peluqueria.security.AuthFilter.usuarioActual;
import static ar.com.peluqueria.util.JsonUtil.RESPUESTA;
import static ar.com.peluqueria.util.JsonUtil.leer;
import static spark.Spark.get;
import static spark.Spark.post;
import static spark.Spark.put;

/** Gestión de usuarios (solo ADMIN; el control de rol está en UsuarioService). */
public class UsuarioController {

    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    public void registrarRutas() {
        // GET /api/usuarios?rol=CLIENTE&q=juan
        get("/api/usuarios", (req, res) -> usuarios.listar(
                usuarioActual(req),
                Parametros.enumeracion(req, "rol", Rol.class),
                Parametros.texto(req, "q")), RESPUESTA);

        get("/api/usuarios/:id", (req, res) ->
                usuarios.obtener(usuarioActual(req), Parametros.id(req)), RESPUESTA);

        post("/api/usuarios", (req, res) -> {
            Usuario creado = usuarios.crear(usuarioActual(req), leer(req.body(), UsuarioRequest.class));
            res.status(201);
            res.header("Location", "/api/usuarios/" + creado.id());
            return creado;
        }, RESPUESTA);

        put("/api/usuarios/:id", (req, res) -> usuarios.actualizar(
                usuarioActual(req), Parametros.id(req), leer(req.body(), UsuarioRequest.class)), RESPUESTA);
    }
}
