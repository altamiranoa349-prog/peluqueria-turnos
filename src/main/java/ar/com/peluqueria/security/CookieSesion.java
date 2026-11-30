package ar.com.peluqueria.security;

import spark.Request;
import spark.Response;

/**
 * Cookie que transporta el token de sesión.
 * <ul>
 *   <li>HttpOnly: JavaScript no puede leerla (un XSS no puede robar la sesión).</li>
 *   <li>SameSite=Strict: el navegador no la manda en pedidos que vienen de otros sitios (protege de CSRF).</li>
 *   <li>Secure (configurable): solo viaja por HTTPS. Se desactiva en desarrollo local (http://localhost).</li>
 *   <li>Sin Max-Age: es una cookie de sesión del navegador; el vencimiento real lo controla el servidor.</li>
 * </ul>
 * Se escribe el header a mano porque la API de cookies de Spark no soporta SameSite.
 */
public class CookieSesion {

    public static final String NOMBRE = "SESION";

    private final boolean segura;

    public CookieSesion(boolean segura) {
        this.segura = segura;
    }

    public String leer(Request req) {
        return req.cookie(NOMBRE);
    }

    public void escribir(Response res, String token) {
        res.raw().addHeader("Set-Cookie", armar(token, ""));
    }

    public void borrar(Response res) {
        res.raw().addHeader("Set-Cookie", armar("", "; Max-Age=0"));
    }

    private String armar(String valor, String extra) {
        return NOMBRE + "=" + valor + "; Path=/; HttpOnly; SameSite=Strict" + (segura ? "; Secure" : "") + extra;
    }
}
