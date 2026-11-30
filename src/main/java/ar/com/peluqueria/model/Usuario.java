package ar.com.peluqueria.model;

/**
 * Usuario del sistema. A propósito NO incluye el hash de la contraseña:
 * así es imposible devolverlo por error en una respuesta JSON.
 */
public record Usuario(
        int id,
        String nombre,
        String email,
        String telefono,
        Rol rol,
        boolean activo) {
}
