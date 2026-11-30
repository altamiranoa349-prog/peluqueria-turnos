package ar.com.peluqueria.controller;

import ar.com.peluqueria.dto.LoginRequest;
import ar.com.peluqueria.dto.RegistroRequest;
import ar.com.peluqueria.security.AuthFilter;
import ar.com.peluqueria.security.CookieSesion;
import ar.com.peluqueria.security.SesionStore;
import ar.com.peluqueria.security.SesionUsuario;
import ar.com.peluqueria.service.AuthService;
import spark.Request;
import spark.Response;

import java.util.Map;

import static ar.com.peluqueria.util.JsonUtil.RESPUESTA;
import static ar.com.peluqueria.util.JsonUtil.leer;
import static spark.Spark.get;
import static spark.Spark.post;

/**
 * Los controladores son "finitos": leen el request, llaman al servicio y devuelven el resultado.
 * No tienen lógica de negocio ni try/catch (de los errores se encarga ManejadorErrores).
 */
public class AuthController {

    private final AuthService auth;
    private final SesionStore sesiones;
    private final CookieSesion cookie;

    public AuthController(AuthService auth, SesionStore sesiones, CookieSesion cookie) {
        this.auth = auth;
        this.sesiones = sesiones;
        this.cookie = cookie;
    }

    public void registrarRutas() {
        post("/api/auth/login", (req, res) -> {
            SesionUsuario usuario = auth.login(leer(req.body(), LoginRequest.class));
            iniciarSesion(req, res, usuario);
            return usuario;
        }, RESPUESTA);

        post("/api/auth/registro", (req, res) -> {
            SesionUsuario usuario = auth.registrar(leer(req.body(), RegistroRequest.class));
            iniciarSesion(req, res, usuario);
            res.status(201);
            return usuario;
        }, RESPUESTA);

        post("/api/auth/logout", (req, res) -> {
            sesiones.eliminar(cookie.leer(req));
            cookie.borrar(res);
            return Map.of("mensaje", "Sesión cerrada.");
        }, RESPUESTA);

        get("/api/auth/yo", (req, res) -> AuthFilter.usuarioActual(req), RESPUESTA);
    }

    /** Descarta la sesión anterior (si había) y crea una nueva: evita la fijación de sesión. */
    private void iniciarSesion(Request req, Response res, SesionUsuario usuario) {
        sesiones.eliminar(cookie.leer(req));
        cookie.escribir(res, sesiones.crear(usuario));
    }
}
