package ar.com.peluqueria.service;

import ar.com.peluqueria.exception.ConflictoException;
import ar.com.peluqueria.exception.ValidacionException;
import ar.com.peluqueria.model.HorarioTrabajo;
import ar.com.peluqueria.model.Intervalo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Escenario fijo para todos los tests:
 * - El peluquero atiende los martes de 09:00 a 13:00 y de 16:00 a 20:00 (horario cortado).
 * - Ese martes ya tiene un turno de 10:00 a 10:30.
 * - "Ahora" es una semana antes, así que el martes está en el futuro.
 */
@DisplayName("Validación de turnos")
class ValidadorTurnosTest {

    private static final LocalDate MARTES = LocalDate.of(2026, 12, 8);
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 1, 12, 0);

    private static final List<HorarioTrabajo> FRANJAS_MARTES = List.of(
            franja(2, "09:00", "13:00"),
            franja(2, "16:00", "20:00"));

    private static final List<Intervalo> OCUPADOS = List.of(
            new Intervalo(martes("10:00"), martes("10:30")));

    @Nested
    @DisplayName("Turnos superpuestos (409)")
    class Superpuestos {

        @ParameterizedTest(name = "{0} a {1} pisa el turno de 10:00 a 10:30 → {2}")
        @CsvSource({
                "09:45, 10:15, se superpone al inicio",
                "10:15, 10:45, se superpone al final",
                "10:10, 10:20, queda adentro",
                "09:30, 11:00, lo contiene",
                "10:00, 10:30, mismo horario exacto",
        })
        void rechazaTurnosQueSeSuperponen(String inicio, String fin, String caso) {
            ConflictoException error = assertThrows(ConflictoException.class,
                    () -> validar(inicio, fin));
            assertEquals(409, error.getStatus());
        }

        @Test
        @DisplayName("acepta un turno que termina justo cuando empieza otro")
        void aceptaTurnoPegadoAntes() {
            assertDoesNotThrow(() -> validar("09:30", "10:00"));
        }

        @Test
        @DisplayName("acepta un turno que empieza justo cuando termina otro")
        void aceptaTurnoPegadoDespues() {
            assertDoesNotThrow(() -> validar("10:30", "11:00"));
        }

        @Test
        @DisplayName("acepta un turno en un horario libre")
        void aceptaHorarioLibre() {
            assertDoesNotThrow(() -> validar("11:00", "11:45"));
        }
    }

    @Nested
    @DisplayName("Turnos en el pasado (400)")
    class EnElPasado {

        @Test
        @DisplayName("rechaza un turno de ayer")
        void rechazaAyer() {
            LocalDateTime ayer = AHORA.minusDays(1);
            ValidacionException error = assertThrows(ValidacionException.class,
                    () -> ValidadorTurnos.validar(ayer, ayer.plusMinutes(30), FRANJAS_MARTES, List.of(), AHORA));
            assertEquals(400, error.getStatus());
        }

        @Test
        @DisplayName("rechaza un turno que empieza exactamente ahora")
        void rechazaAhora() {
            assertThrows(ValidacionException.class,
                    () -> ValidadorTurnos.validar(AHORA, AHORA.plusMinutes(30), FRANJAS_MARTES, List.of(), AHORA));
        }
    }

    @Nested
    @DisplayName("Fuera del horario laboral (400)")
    class FueraDeHorario {

        @ParameterizedTest(name = "{0} a {1} → {2}")
        @CsvSource({
                "08:30, 09:00, antes de abrir",
                "13:30, 14:00, en el hueco del mediodía",
                "12:45, 13:15, empieza adentro pero termina después del cierre",
                "12:30, 16:30, ocupa las dos franjas y el hueco del medio",
                "20:00, 20:30, después de cerrar",
        })
        void rechazaFueraDeLasFranjas(String inicio, String fin, String caso) {
            ValidacionException error = assertThrows(ValidacionException.class,
                    () -> validar(inicio, fin));
            assertEquals(400, error.getStatus());
        }

        @Test
        @DisplayName("acepta un turno que termina justo al cierre de la franja")
        void aceptaTerminarAlCierre() {
            assertDoesNotThrow(() -> validar("12:30", "13:00"));
        }

        @Test
        @DisplayName("rechaza un día en que el peluquero no trabaja")
        void rechazaDiaQueNoTrabaja() {
            LocalDateTime lunes = MARTES.minusDays(1).atTime(10, 0);
            assertThrows(ValidacionException.class,
                    () -> ValidadorTurnos.validar(lunes, lunes.plusMinutes(30), FRANJAS_MARTES, List.of(), AHORA));
        }

        @Test
        @DisplayName("no permite turnos que crucen la medianoche")
        void noCruzaMedianoche() {
            List<HorarioTrabajo> todoElDia = List.of(franja(2, "00:00", "23:59"));
            LocalDateTime inicio = martes("23:45");
            assertFalse(ValidadorTurnos.dentroDeHorario(inicio, inicio.plusMinutes(30), todoElDia));
        }
    }

    // ---- utilidades ----

    private static void validar(String inicio, String fin) {
        ValidadorTurnos.validar(martes(inicio), martes(fin), FRANJAS_MARTES, OCUPADOS, AHORA);
    }

    private static LocalDateTime martes(String hora) {
        return MARTES.atTime(LocalTime.parse(hora));
    }

    static HorarioTrabajo franja(int dia, String desde, String hasta) {
        return new HorarioTrabajo(null, dia, LocalTime.parse(desde), LocalTime.parse(hasta));
    }
}
