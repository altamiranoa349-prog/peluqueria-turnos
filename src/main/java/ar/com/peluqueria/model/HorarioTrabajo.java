package ar.com.peluqueria.model;

import java.time.LocalTime;

/**
 * Franja semanal en la que atiende un peluquero.
 * diaSemana sigue ISO 8601 (1 = lunes ... 7 = domingo), igual que java.time.DayOfWeek.
 */
public record HorarioTrabajo(
        Integer id,
        int diaSemana,
        LocalTime horaInicio,
        LocalTime horaFin) {

    /** true si el rango [inicio, fin] entra completo dentro de esta franja. */
    public boolean contiene(LocalTime inicio, LocalTime fin) {
        return !inicio.isBefore(horaInicio) && !fin.isAfter(horaFin);
    }
}
