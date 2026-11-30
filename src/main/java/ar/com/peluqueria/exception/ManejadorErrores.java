package ar.com.peluqueria.exception;

import ar.com.peluqueria.dto.ErrorResponse;
import ar.com.peluqueria.util.JsonUtil;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import spark.Response;

import java.util.List;

import static spark.Spark.exception;
import static spark.Spark.internalServerError;
import static spark.Spark.notFound;

/**
 * Manejo centralizado de errores: ningún controlador tiene try/catch.
 * Toda excepción termina acá y se convierte en un JSON con el código HTTP que corresponde.
 */
public final class ManejadorErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorErrores.class);
    private static final String MENSAJE_500 = "Ocurrió un error inesperado. Intentá de nuevo más tarde.";

    private ManejadorErrores() {
    }

    public static void registrar() {
        // Errores de negocio conocidos (400, 401, 403, 404, 409)
        exception(ApiException.class, (e, req, res) ->
                responder(res, e.getStatus(), e.getMessage(), e.getDetalles()));

        // JSON mal formado o con tipos incorrectos (ej.: "precio": "abc")
        exception(JsonParseException.class, (e, req, res) ->
                responder(res, 400, "El cuerpo de la petición no es un JSON válido o tiene tipos incorrectos.", List.of()));

        // Cualquier otra cosa es un bug: se registra completo en el log,
        // pero al cliente no se le filtran detalles internos.
        exception(Exception.class, (e, req, res) -> {
            log.error("Error no controlado en {} {}", req.requestMethod(), req.pathInfo(), e);
            responder(res, 500, MENSAJE_500, List.of());
        });

        notFound((req, res) -> {
            res.type("application/json; charset=utf-8");
            return JsonUtil.aJson(new ErrorResponse(404, "Recurso no encontrado.", List.of()));
        });

        internalServerError((req, res) -> {
            res.type("application/json; charset=utf-8");
            return JsonUtil.aJson(new ErrorResponse(500, MENSAJE_500, List.of()));
        });
    }

    private static void responder(Response res, int status, String mensaje, List<String> detalles) {
        res.status(status);
        res.type("application/json; charset=utf-8");
        res.body(JsonUtil.aJson(new ErrorResponse(status, mensaje, detalles)));
    }
}
