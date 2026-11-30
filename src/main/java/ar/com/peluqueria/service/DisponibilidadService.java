package ar.com.peluqueria.service;

import ar.com.peluqueria.dto.DisponibilidadResponse;
import ar.com.peluqueria.exception.NoEncontradoException;
import ar.com.peluqueria.exception.ValidacionException;
import ar.com.peluqueria.model.HorarioTrabajo;
import ar.com.peluqueria.model.Intervalo;
import ar.com.peluqueria.model.Peluquero;
import ar.com.peluqueria.model.Servicio;
import ar.com.peluqueria.repository.HorarioRepository;
import ar.com.peluqueria.repository.PeluqueroRepository;
import ar.com.peluqueria.repository.ServicioRepository;
import ar.com.peluqueria.repository.TurnoRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Calcula los horarios en los que se puede reservar un servicio con un peluquero en una fecha. */
public class DisponibilidadService {

    /** Cada cuántos minutos se ofrece un horario de inicio (09:00, 09:15, 09:30...). */
    public static final int INTERVALO_MINUTOS = 15;

    private final PeluqueroRepository peluqueros;
    private final ServicioRepository servicios;
    private final HorarioRepository horarios;
    private final TurnoRepository turnos;
    private final Clock reloj;

    public DisponibilidadService(PeluqueroRepository peluqueros, ServicioRepository servicios,
                                 HorarioRepository horarios, TurnoRepository turnos, Clock reloj) {
        this.peluqueros = peluqueros;
        this.servicios = servicios;
        this.horarios = horarios;
        this.turnos = turnos;
        this.reloj = reloj;
    }

    public DisponibilidadResponse consultar(int peluqueroId, int servicioId, LocalDate fecha) {
        Peluquero peluquero = peluqueros.buscarPorId(peluqueroId)
                .filter(Peluquero::activo)
                .orElseThrow(() -> new NoEncontradoException("Peluquero no encontrado."));
        Servicio servicio = servicios.buscarPorId(servicioId)
                .filter(Servicio::activo)
                .orElseThrow(() -> new NoEncontradoException("Servicio no encontrado."));
        if (fecha.isBefore(LocalDate.now(reloj))) {
            throw new ValidacionException("La fecha no puede ser anterior a hoy.");
        }

        List<LocalTime> libres = calcular(
                fecha,
                servicio.duracionMinutos(),
                horarios.porPeluqueroYDia(peluquero.id(), fecha.getDayOfWeek().getValue()),
                turnos.ocupados(peluquero.id(), fecha),
                LocalDateTime.now(reloj));
        return new DisponibilidadResponse(fecha, peluquero.id(), servicio.id(), servicio.duracionMinutos(), libres);
    }

    /**
     * Recorre cada franja de trabajo en pasos de INTERVALO_MINUTOS y se queda con los inicios donde
     * el servicio entra completo, no está en el pasado y no pisa ningún turno ocupado.
     * Lógica pura (sin base de datos), testeable con JUnit.
     */
    public static List<LocalTime> calcular(LocalDate fecha, int duracionMinutos, List<HorarioTrabajo> franjas,
                                           List<Intervalo> ocupados, LocalDateTime ahora) {
        List<LocalTime> libres = new ArrayList<>();
        List<HorarioTrabajo> ordenadas = franjas.stream()
                .sorted(Comparator.comparing(HorarioTrabajo::horaInicio))
                .toList();

        for (HorarioTrabajo franja : ordenadas) {
            // Se itera con LocalDateTime (y no LocalTime) para que nunca "dé la vuelta" a la medianoche.
            LocalDateTime finFranja = fecha.atTime(franja.horaFin());
            for (LocalDateTime inicio = fecha.atTime(franja.horaInicio());
                 !inicio.plusMinutes(duracionMinutos).isAfter(finFranja);
                 inicio = inicio.plusMinutes(INTERVALO_MINUTOS)) {

                LocalDateTime fin = inicio.plusMinutes(duracionMinutos);
                if (inicio.isAfter(ahora) && !ValidadorTurnos.seSuperpone(inicio, fin, ocupados)) {
                    libres.add(inicio.toLocalTime());
                }
            }
        }
        return libres;
    }
}
