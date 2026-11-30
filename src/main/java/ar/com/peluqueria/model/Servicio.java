package ar.com.peluqueria.model;

import java.math.BigDecimal;

public record Servicio(
        int id,
        String nombre,
        String descripcion,
        int duracionMinutos,
        BigDecimal precio,
        boolean activo) {
}
