package ar.com.peluqueria.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Turno con los nombres de cliente, peluquero y servicio ya resueltos para mostrar. */
public record Turno(
        int id,
        int clienteId,
        String clienteNombre,
        int peluqueroId,
        String peluqueroNombre,
        int servicioId,
        String servicioNombre,
        LocalDateTime inicio,
        LocalDateTime fin,
        BigDecimal precio,
        EstadoTurno estado,
        String notas) {
}
