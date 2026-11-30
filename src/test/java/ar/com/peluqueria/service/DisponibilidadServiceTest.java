package ar.com.peluqueria.service;

import ar.com.peluqueria.model.HorarioTrabajo;
import ar.com.peluqueria.model.Intervalo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static ar.com.peluqueria.service.ValidadorTurnosTest.franja;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Cálculo de horarios disponibles")
class DisponibilidadServiceTest {

    private static final LocalDate MARTES = LocalDate.of(2026, 12, 8);
    private static final LocalDateTime SEMANA_ANTERIOR = LocalDateTime.of(2026, 12, 1, 12, 0);
    private static final List<HorarioTrabajo> HORARIO_CORTADO = List.of(
            franja(2, "09:00", "13:00"),
            franja(2, "16:00", "20:00"));

    @Test
    @DisplayName("en un día libre ofrece cada 15 minutos mientras el servicio entre completo en la franja")
    void diaLibre() {
        List<LocalTime> libres = calcular(30, HORARIO_CORTADO, List.of(), SEMANA_ANTERIOR);

        assertEquals(hora("09:00"), libres.get(0));
        assertTrue(libres.contains(hora("12:30")), "12:30 + 30 min termina justo al cierre");
        assertFalse(libres.contains(hora("12:45")), "12:45 + 30 min se pasaría del cierre");
        assertFalse(libres.contains(hora("14:00")), "el mediodía no es horario de atención");
        assertEquals(hora("19:30"), libres.get(libres.size() - 1));
        assertEquals(30, libres.size()); // 15 a la mañana + 15 a la tarde
    }

    @Test
    @DisplayName("descarta los inicios que pisarían un turno ya tomado")
    void descartaOcupados() {
        List<Intervalo> ocupados = List.of(new Intervalo(MARTES.atTime(10, 0), MARTES.atTime(10, 30)));

        List<LocalTime> libres = calcular(30, HORARIO_CORTADO, ocupados, SEMANA_ANTERIOR);

        assertTrue(libres.contains(hora("09:30")), "09:30 a 10:00 termina justo cuando empieza el ocupado");
        assertFalse(libres.contains(hora("09:45")));
        assertFalse(libres.contains(hora("10:00")));
        assertFalse(libres.contains(hora("10:15")));
        assertTrue(libres.contains(hora("10:30")), "10:30 empieza justo cuando termina el ocupado");
    }

    @Test
    @DisplayName("si la fecha es hoy, no ofrece horarios que ya pasaron")
    void noOfreceHorariosPasados() {
        LocalDateTime hoyALas1105 = MARTES.atTime(11, 5);

        List<LocalTime> libres = calcular(30, HORARIO_CORTADO, List.of(), hoyALas1105);

        assertEquals(hora("11:15"), libres.get(0));
    }

    @Test
    @DisplayName("sin franjas de trabajo ese día, no hay horarios")
    void sinFranjas() {
        assertTrue(calcular(30, List.of(), List.of(), SEMANA_ANTERIOR).isEmpty());
    }

    @Test
    @DisplayName("un servicio más largo que cualquier franja no tiene horarios")
    void servicioMasLargoQueLaFranja() {
        assertTrue(calcular(300, HORARIO_CORTADO, List.of(), SEMANA_ANTERIOR).isEmpty());
    }

    @Test
    @DisplayName("devuelve los horarios ordenados aunque las franjas vengan desordenadas")
    void ordenaLasFranjas() {
        List<HorarioTrabajo> desordenadas = List.of(franja(2, "16:00", "17:00"), franja(2, "09:00", "10:00"));

        List<LocalTime> libres = calcular(30, desordenadas, List.of(), SEMANA_ANTERIOR);

        assertEquals(List.of(hora("09:00"), hora("09:15"), hora("09:30"),
                hora("16:00"), hora("16:15"), hora("16:30")), libres);
    }

    @Test
    @DisplayName("todo horario ofrecido pasa la validación de turnos (las dos reglas son coherentes)")
    void coherenteConElValidador() {
        List<Intervalo> ocupados = List.of(
                new Intervalo(MARTES.atTime(10, 0), MARTES.atTime(10, 30)),
                new Intervalo(MARTES.atTime(17, 15), MARTES.atTime(18, 0)));
        int duracion = 45;

        for (LocalTime libre : calcular(duracion, HORARIO_CORTADO, ocupados, SEMANA_ANTERIOR)) {
            LocalDateTime inicio = MARTES.atTime(libre);
            assertDoesNotThrow(
                    () -> ValidadorTurnos.validar(inicio, inicio.plusMinutes(duracion), HORARIO_CORTADO, ocupados, SEMANA_ANTERIOR),
                    "el horario " + libre + " se ofreció pero el validador lo rechaza");
        }
    }

    private static List<LocalTime> calcular(int duracion, List<HorarioTrabajo> franjas,
                                            List<Intervalo> ocupados, LocalDateTime ahora) {
        return DisponibilidadService.calcular(MARTES, duracion, franjas, ocupados, ahora);
    }

    private static LocalTime hora(String texto) {
        return LocalTime.parse(texto);
    }
}
