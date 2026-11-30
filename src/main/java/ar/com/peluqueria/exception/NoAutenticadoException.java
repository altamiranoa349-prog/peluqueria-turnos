package ar.com.peluqueria.exception;

import java.util.List;

/** 401 - No hay sesión iniciada o las credenciales son incorrectas. */
public class NoAutenticadoException extends ApiException {

    public NoAutenticadoException() {
        this("Tenés que iniciar sesión.");
    }

    public NoAutenticadoException(String mensaje) {
        super(401, mensaje, List.of());
    }
}
