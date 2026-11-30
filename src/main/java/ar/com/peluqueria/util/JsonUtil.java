package ar.com.peluqueria.util;

import ar.com.peluqueria.exception.ValidacionException;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import spark.ResponseTransformer;

import java.lang.reflect.Type;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.function.Function;

/** Conversión JSON <-> objetos. Las fechas viajan en ISO 8601 (2026-12-08, 09:30, 2026-12-08T09:30). */
public final class JsonUtil {

    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .registerTypeAdapter(LocalDate.class, new AdaptadorIso<>(LocalDate::parse, "AAAA-MM-DD"))
            .registerTypeAdapter(LocalTime.class, new AdaptadorIso<>(LocalTime::parse, "HH:MM"))
            .registerTypeAdapter(LocalDateTime.class, new AdaptadorIso<>(LocalDateTime::parse, "AAAA-MM-DDTHH:MM"))
            .create();

    /** Lo usan las rutas de Spark para convertir lo que devuelve el controlador en JSON. */
    public static final ResponseTransformer RESPUESTA = JsonUtil::aJson;

    private JsonUtil() {
    }

    public static String aJson(Object objeto) {
        return GSON.toJson(objeto);
    }

    public static <T> T leer(String cuerpo, Class<T> tipo) {
        T resultado = (cuerpo == null || cuerpo.isBlank()) ? null : GSON.fromJson(cuerpo, tipo);
        if (resultado == null) {
            throw new ValidacionException("Falta el cuerpo de la petición (JSON).");
        }
        return resultado;
    }

    /** Serializa con toString() (que en java.time ya es ISO) y parsea con un mensaje de error claro. */
    private record AdaptadorIso<T>(Function<String, T> parser, String formato)
            implements JsonSerializer<T>, JsonDeserializer<T> {

        @Override
        public JsonElement serialize(T valor, Type tipo, JsonSerializationContext contexto) {
            return new JsonPrimitive(valor.toString());
        }

        @Override
        public T deserialize(JsonElement json, Type tipo, JsonDeserializationContext contexto) {
            try {
                return parser.apply(json.getAsString());
            } catch (DateTimeParseException | IllegalStateException | UnsupportedOperationException e) {
                throw new ValidacionException("Formato de fecha/hora inválido: " + json + ". Se esperaba " + formato + ".");
            }
        }
    }
}
