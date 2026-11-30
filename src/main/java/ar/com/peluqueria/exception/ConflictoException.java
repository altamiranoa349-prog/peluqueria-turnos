package ar.com.peluqueria.exception;

import java.util.List;

/** 409 - La operación choca con el estado actual (turno superpuesto, email repetido, turno ya cancelado...). */
public class ConflictoException extends ApiException {

    public ConflictoException(String mensaje) {
        super(409, mensaje, List.of());
    }
}
