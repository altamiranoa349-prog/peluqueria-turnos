package ar.com.peluqueria.dto;

import java.math.BigDecimal;

public record ServicioRequest(
        String nombre,
        String descripcion,
        Integer duracionMinutos,
        BigDecimal precio,
        Boolean activo) {
}
