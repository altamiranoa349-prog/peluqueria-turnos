package ar.com.peluqueria.dto;

import java.time.LocalDateTime;

/**
 * Pedido de reserva. "inicio" es hora local de Río Cuarto (ej.: 2026-12-08T09:30).
 * clienteId solo lo usa el ADMIN (reserva por teléfono); para un CLIENTE se toma de la sesión.
 */
public record TurnoRequest(
        Integer peluqueroId,
        Integer servicioId,
        LocalDateTime inicio,
        String notas,
        Integer clienteId) {
}
