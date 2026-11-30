package ar.com.peluqueria.security;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sesiones del lado del servidor, guardadas en memoria.
 * <p>
 * El navegador solo recibe un token aleatorio (256 bits) en una cookie HttpOnly; todos los datos
 * de la sesión quedan en el servidor. Ventajas frente a un JWT para este caso:
 * cerrar sesión o desactivar un usuario corta su acceso al instante, y el token no se puede
 * leer desde JavaScript (protege ante XSS).
 * <p>
 * La sesión vence tras un tiempo sin actividad. Si se reinicia el servidor, los usuarios
 * deben volver a iniciar sesión (para escalar a varias instancias se movería a Redis o a una tabla).
 */
public class SesionStore {

    private record Sesion(SesionUsuario usuario, Instant vence) {
    }

    private final Map<String, Sesion> sesiones = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Duration inactividadMaxima;
    private final Clock reloj;

    public SesionStore(Duration inactividadMaxima, Clock reloj) {
        this.inactividadMaxima = inactividadMaxima;
        this.reloj = reloj;
    }

    /** Crea una sesión nueva y devuelve su token. */
    public String crear(SesionUsuario usuario) {
        purgarVencidas();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sesiones.put(token, new Sesion(usuario, reloj.instant().plus(inactividadMaxima)));
        return token;
    }

    /** Busca la sesión del token y, si sigue vigente, extiende su vencimiento (expiración por inactividad). */
    public Optional<SesionUsuario> buscar(String token) {
        if (token == null) {
            return Optional.empty();
        }
        Sesion sesion = sesiones.get(token);
        Instant ahora = reloj.instant();
        if (sesion == null || sesion.vence().isBefore(ahora)) {
            sesiones.remove(token);
            return Optional.empty();
        }
        sesiones.put(token, new Sesion(sesion.usuario(), ahora.plus(inactividadMaxima)));
        return Optional.of(sesion.usuario());
    }

    public void eliminar(String token) {
        if (token != null) {
            sesiones.remove(token);
        }
    }

    /** Cierra todas las sesiones de un usuario (al desactivarlo, cambiarle el rol o la contraseña). */
    public void eliminarDeUsuario(int usuarioId) {
        sesiones.values().removeIf(s -> s.usuario().usuarioId() == usuarioId);
    }

    private void purgarVencidas() {
        Instant ahora = reloj.instant();
        sesiones.values().removeIf(s -> s.vence().isBefore(ahora));
    }
}
