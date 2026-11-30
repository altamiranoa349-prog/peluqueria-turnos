package ar.com.peluqueria.security;

import ar.com.peluqueria.exception.NoAutenticadoException;
import spark.Filter;
import spark.Request;
import spark.Response;

import java.util.Set;

/**
 * Filtro que corre antes de cada ruta /api/*: exige una sesión válida (si no, 401)
 * y deja el usuario logueado disponible para el controlador.
 * Qué puede hacer cada rol se decide después, en la capa de servicio (clase Permisos).
 */
public class AuthFilter implements Filter {

    private static final String ATRIBUTO_USUARIO = "usuario";
    private static final Set<String> RUTAS_PUBLICAS = Set.of(
            "/api/auth/login",
            "/api/auth/registro",
            "/api/auth/logout",
            "/api/salud");

    private final SesionStore sesiones;
    private final CookieSesion cookie;

    public AuthFilter(SesionStore sesiones, CookieSesion cookie) {
        this.sesiones = sesiones;
        this.cookie = cookie;
    }

    @Override
    public void handle(Request req, Response res) {
        if (RUTAS_PUBLICAS.contains(req.pathInfo())) {
            return;
        }
        SesionUsuario usuario = sesiones.buscar(cookie.leer(req))
                .orElseThrow(NoAutenticadoException::new);
        req.attribute(ATRIBUTO_USUARIO, usuario);
    }

    /** Usuario logueado del request actual (lo dejó el filtro). */
    public static SesionUsuario usuarioActual(Request req) {
        SesionUsuario usuario = req.attribute(ATRIBUTO_USUARIO);
        if (usuario == null) {
            throw new NoAutenticadoException();
        }
        return usuario;
    }
}
