package ar.com.peluqueria.security;

import ar.com.peluqueria.model.Rol;

/**
 * Lo que la sesión recuerda del usuario logueado. Es también lo que devuelve /api/auth/yo.
 * peluqueroId solo tiene valor si el rol es PELUQUERO.
 */
public record SesionUsuario(
        int usuarioId,
        String nombre,
        String email,
        Rol rol,
        Integer peluqueroId) {
}
