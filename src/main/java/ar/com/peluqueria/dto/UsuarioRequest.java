package ar.com.peluqueria.dto;

import ar.com.peluqueria.model.Rol;

/** Alta o modificación de un usuario por parte del ADMIN. En la modificación, password es opcional. */
public record UsuarioRequest(
        String nombre,
        String email,
        String password,
        String telefono,
        Rol rol,
        Boolean activo) {
}
