package ar.com.peluqueria.service;

import ar.com.peluqueria.exception.ConflictoException;
import ar.com.peluqueria.exception.ValidacionException;
import ar.com.peluqueria.model.HorarioTrabajo;
import ar.com.peluqueria.model.Intervalo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Reglas para que un turno sea válido. Es lógica pura: recibe todos los datos por parámetro
 * (incluso "ahora"), no toca la base ni el reloj, y por eso se puede testear con JUnit sin mocks.
 */
public final class ValidadorTurnos {

    private ValidadorTurnos() {
    }

    /**
     * @param franjasDelDia horarios de trabajo del peluquero para ese día de la semana
     * @param ocupados      turnos no cancelados del peluquero en esa fecha
     * @throws ValidacionException (400) si es en el pasado o fuera del horario laboral
     * @throws ConflictoException  (409) si se superpone con otro turno
     */
    public static void validar(LocalDateTime inicio, LocalDateTime fin, List<HorarioTrabajo> franjasDelDia,
                               List<Intervalo> ocupados, LocalDateTime ahora) {
        if (!inicio.isAfter(ahora)) {
            throw new ValidacionException("No se pueden reservar turnos en el pasado.");
        }
        if (!dentroDeHorario(inicio, fin, franjasDelDia)) {
            throw new ValidacionException("El turno queda fuera del horario de atención del peluquero.");
        }
        if (seSuperpone(inicio, fin, ocupados)) {
            throw new ConflictoException("El peluquero ya tiene un turno en ese horario.");
        }
    }

    /** El turno completo (inicio y fin) tiene que entrar en UNA misma franja del día. */
    public static boolean dentroDeHorario(LocalDateTime inicio, LocalDateTime fin, List<HorarioTrabajo> franjas) {
        if (!inicio.toLocalDate().equals(fin.toLocalDate())) {
            return false; // no se permiten turnos que crucen la medianoche
        }
        int dia = inicio.getDayOfWeek().getValue();
        return franjas.stream()
                .anyMatch(f -> f.diaSemana() == dia && f.contiene(inicio.toLocalTime(), fin.toLocalTime()));
    }

    public static boolean seSuperpone(LocalDateTime inicio, LocalDateTime fin, List<Intervalo> ocupados) {
        return ocupados.stream().anyMatch(o -> o.seSuperponeCon(inicio, fin));
    }
}
