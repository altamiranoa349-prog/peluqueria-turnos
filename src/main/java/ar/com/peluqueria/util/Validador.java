package ar.com.peluqueria.util;

import ar.com.peluqueria.exception.ValidacionException;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Acumula errores de validación para devolverlos todos juntos (y no de a uno):
 * <pre>
 * new Validador()
 *     .requerido(req.nombre(), "nombre")
 *     .email(req.email(), "email")
 *     .validar();   // lanza ValidacionException (400) si hubo algún error
 * </pre>
 */
public final class Validador {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final List<String> errores = new ArrayList<>();

    public Validador requerido(Object valor, String campo) {
        if (valor == null || (valor instanceof String texto && texto.isBlank())) {
            errores.add("El campo '" + campo + "' es obligatorio.");
        }
        return this;
    }

    public Validador maxLongitud(String valor, int maximo, String campo) {
        if (valor != null && valor.trim().length() > maximo) {
            errores.add("El campo '" + campo + "' admite hasta " + maximo + " caracteres.");
        }
        return this;
    }

    public Validador email(String valor, String campo) {
        if (valor != null && !valor.isBlank() && !EMAIL.matcher(valor.trim()).matches()) {
            errores.add("El campo '" + campo + "' no es un email válido.");
        }
        return this;
    }

    /** Regla libre: si no se cumple, agrega el mensaje. */
    public Validador regla(boolean seCumple, String mensaje) {
        if (!seCumple) {
            errores.add(mensaje);
        }
        return this;
    }

    public void validar() {
        if (!errores.isEmpty()) {
            throw new ValidacionException("Hay datos inválidos.", errores);
        }
    }

    /** Recorta espacios y convierte "" en null, para no guardar textos vacíos. */
    public static String limpiar(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }
}
