package ar.com.peluqueria.exception;

import java.util.List;

/**
 * Base de los errores "esperables" de la API. Cada subclase fija su código HTTP,
 * así el código de negocio solo dice QUÉ pasó y el ManejadorErrores decide CÓMO responder.
 */
public abstract class ApiException extends RuntimeException {

    private final int status;
    private final List<String> detalles;

    protected ApiException(int status, String mensaje, List<String> detalles) {
        super(mensaje);
        this.status = status;
        this.detalles = List.copyOf(detalles);
    }

    public int getStatus() {
        return status;
    }

    public List<String> getDetalles() {
        return detalles;
    }
}
