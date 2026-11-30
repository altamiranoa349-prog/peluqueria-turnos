package ar.com.peluqueria.exception;

import java.util.List;

/** 400 - Datos de entrada inválidos. */
public class ValidacionException extends ApiException {

    public ValidacionException(String mensaje) {
        super(400, mensaje, List.of());
    }

    public ValidacionException(String mensaje, List<String> detalles) {
        super(400, mensaje, detalles);
    }
}
