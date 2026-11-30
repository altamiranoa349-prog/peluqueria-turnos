package ar.com.peluqueria.exception;

import java.util.List;

/** 403 - Hay sesión, pero el rol no permite la acción. */
public class AccesoDenegadoException extends ApiException {

    public AccesoDenegadoException() {
        this("No tenés permiso para realizar esta acción.");
    }

    public AccesoDenegadoException(String mensaje) {
        super(403, mensaje, List.of());
    }
}
