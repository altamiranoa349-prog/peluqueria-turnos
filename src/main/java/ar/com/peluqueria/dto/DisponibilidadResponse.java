package ar.com.peluqueria.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record DisponibilidadResponse(
        LocalDate fecha,
        int peluqueroId,
        int servicioId,
        int duracionMinutos,
        List<LocalTime> horarios) {
}
