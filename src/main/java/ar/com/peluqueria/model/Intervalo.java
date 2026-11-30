package ar.com.peluqueria.model;

import java.time.LocalDateTime;

/**
 * Rango de tiempo semiabierto [inicio, fin): un turno que termina a las 10:00
 * NO se superpone con otro que empieza a las 10:00.
 */
public record Intervalo(LocalDateTime inicio, LocalDateTime fin) {

    public boolean seSuperponeCon(LocalDateTime otroInicio, LocalDateTime otroFin) {
        return inicio.isBefore(otroFin) && otroInicio.isBefore(fin);
    }
}
