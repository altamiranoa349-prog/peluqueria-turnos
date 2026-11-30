package ar.com.peluqueria.dto;

/** Registro público: siempre crea un usuario con rol CLIENTE. */
public record RegistroRequest(String nombre, String email, String password, String telefono) {
}
