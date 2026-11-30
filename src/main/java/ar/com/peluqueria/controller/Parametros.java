package ar.com.peluqueria.controller;

import ar.com.peluqueria.exception.ValidacionException;
import spark.Request;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Locale;

/** Lectura de parámetros de la URL con validación y mensajes claros (400 si el formato es incorrecto). */
final class Parametros {

    private Parametros() {
    }

    /** El ":id" de rutas como /api/turnos/:id */
    static int id(Request req) {
        return aEntero(req.params(":id"), "id");
    }

    static Integer entero(Request req, String nombre) {
        String valor = texto(req, nombre);
        return valor == null ? null : aEntero(valor, nombre);
    }

    static int enteroRequerido(Request req, String nombre) {
        Integer valor = entero(req, nombre);
        if (valor == null) {
            throw new ValidacionException("Falta el parámetro '" + nombre + "'.");
        }
        return valor;
    }

    static LocalDate fecha(Request req, String nombre) {
        String valor = texto(req, nombre);
        if (valor == null) {
            return null;
        }
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException e) {
            throw new ValidacionException("El parámetro '" + nombre + "' debe tener formato AAAA-MM-DD.");
        }
    }

    static LocalDate fechaRequerida(Request req, String nombre) {
        LocalDate valor = fecha(req, nombre);
        if (valor == null) {
            throw new ValidacionException("Falta el parámetro '" + nombre + "'.");
        }
        return valor;
    }

    static <E extends Enum<E>> E enumeracion(Request req, String nombre, Class<E> tipo) {
        String valor = texto(req, nombre);
        if (valor == null) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, valor.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ValidacionException("El parámetro '" + nombre + "' debe ser uno de: "
                    + Arrays.toString(tipo.getEnumConstants()) + ".");
        }
    }

    static boolean booleano(Request req, String nombre) {
        return "true".equalsIgnoreCase(texto(req, nombre));
    }

    static String texto(Request req, String nombre) {
        String valor = req.queryParams(nombre);
        return (valor == null || valor.isBlank()) ? null : valor.trim();
    }

    private static int aEntero(String valor, String nombre) {
        try {
            return Integer.parseInt(valor);
        } catch (NumberFormatException e) {
            throw new ValidacionException("El parámetro '" + nombre + "' debe ser un número entero.");
        }
    }
}
