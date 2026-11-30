package ar.com.peluqueria.exception;

import java.util.List;

/** 404 - El recurso pedido no existe. */
public class NoEncontradoException extends ApiException {

    public NoEncontradoException(String mensaje) {
        super(404, mensaje, List.of());
    }
}
