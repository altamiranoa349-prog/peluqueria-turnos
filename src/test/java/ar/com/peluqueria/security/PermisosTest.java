package ar.com.peluqueria.security;

import ar.com.peluqueria.dto.FiltroTurnos;
import ar.com.peluqueria.exception.AccesoDenegadoException;
import ar.com.peluqueria.model.EstadoTurno;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.model.Turno;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Personajes (mismos que los datos de prueba):
 * Carla es ADMIN; Martín y Lucía son peluqueros; Juan y Sofía son clientes.
 * El turno de prueba es de Juan, con Martín.
 */
@DisplayName("Permisos por rol")
class PermisosTest {

    private static final SesionUsuario CARLA_ADMIN = new SesionUsuario(1, "Carla", "admin@x.com", Rol.ADMIN, null);
    private static final SesionUsuario MARTIN = new SesionUsuario(2, "Martín", "martin@x.com", Rol.PELUQUERO, 1);
    private static final SesionUsuario LUCIA = new SesionUsuario(3, "Lucía", "lucia@x.com", Rol.PELUQUERO, 2);
    private static final SesionUsuario JUAN = new SesionUsuario(4, "Juan", "juan@x.com", Rol.CLIENTE, null);
    private static final SesionUsuario SOFIA = new SesionUsuario(5, "Sofía", "sofia@x.com", Rol.CLIENTE, null);

    private static final Turno TURNO_DE_JUAN_CON_MARTIN = new Turno(
            10, JUAN.usuarioId(), "Juan", MARTIN.peluqueroId(), "Martín", 1, "Corte",
            LocalDateTime.of(2026, 12, 8, 10, 0), LocalDateTime.of(2026, 12, 8, 10, 30),
            new BigDecimal("8000"), EstadoTurno.PENDIENTE, null);

    @Nested
    @DisplayName("Ver y cancelar un turno")
    class VerYCancelar {

        @Test
        @DisplayName("el admin ve y cancela cualquier turno")
        void admin() {
            assertTrue(Permisos.puedeVerTurno(CARLA_ADMIN, TURNO_DE_JUAN_CON_MARTIN));
            assertTrue(Permisos.puedeCancelarTurno(CARLA_ADMIN, TURNO_DE_JUAN_CON_MARTIN));
        }

        @Test
        @DisplayName("el cliente ve y cancela solo sus propios turnos")
        void cliente() {
            assertTrue(Permisos.puedeVerTurno(JUAN, TURNO_DE_JUAN_CON_MARTIN));
            assertTrue(Permisos.puedeCancelarTurno(JUAN, TURNO_DE_JUAN_CON_MARTIN));

            assertFalse(Permisos.puedeVerTurno(SOFIA, TURNO_DE_JUAN_CON_MARTIN), "Sofía no puede ver el turno de Juan");
            assertFalse(Permisos.puedeCancelarTurno(SOFIA, TURNO_DE_JUAN_CON_MARTIN), "Sofía no puede cancelar el turno de Juan");
        }

        @Test
        @DisplayName("el peluquero ve y cancela solo los turnos de su agenda")
        void peluquero() {
            assertTrue(Permisos.puedeVerTurno(MARTIN, TURNO_DE_JUAN_CON_MARTIN));
            assertTrue(Permisos.puedeCancelarTurno(MARTIN, TURNO_DE_JUAN_CON_MARTIN));

            assertFalse(Permisos.puedeVerTurno(LUCIA, TURNO_DE_JUAN_CON_MARTIN), "Lucía no ve la agenda de Martín");
            assertFalse(Permisos.puedeCancelarTurno(LUCIA, TURNO_DE_JUAN_CON_MARTIN));
        }
    }

    @Nested
    @DisplayName("Completar un turno")
    class Completar {

        @Test
        @DisplayName("lo completan el peluquero del turno y el admin")
        void peluqueroDelTurnoYAdmin() {
            assertTrue(Permisos.puedeCompletarTurno(MARTIN, TURNO_DE_JUAN_CON_MARTIN));
            assertTrue(Permisos.puedeCompletarTurno(CARLA_ADMIN, TURNO_DE_JUAN_CON_MARTIN));
        }

        @Test
        @DisplayName("no lo completan otro peluquero ni el cliente, aunque sea su turno")
        void nadieMas() {
            assertFalse(Permisos.puedeCompletarTurno(LUCIA, TURNO_DE_JUAN_CON_MARTIN));
            assertFalse(Permisos.puedeCompletarTurno(JUAN, TURNO_DE_JUAN_CON_MARTIN));
        }
    }

    @Test
    @DisplayName("reservan turnos los clientes y el admin, pero no los peluqueros")
    void crearTurno() {
        assertTrue(Permisos.puedeCrearTurno(JUAN));
        assertTrue(Permisos.puedeCrearTurno(CARLA_ADMIN));
        assertFalse(Permisos.puedeCrearTurno(MARTIN));
    }

    @Nested
    @DisplayName("Alcance del listado de turnos")
    class AlcanceDelListado {

        /** Filtro "malicioso": pide los turnos de otro cliente y de otro peluquero. */
        private final FiltroTurnos filtroPedido = new FiltroTurnos(null, null, 2, SOFIA.usuarioId(), null, null);

        @Test
        @DisplayName("al cliente se le fuerza su propio id, ignorando el que pidió")
        void cliente() {
            FiltroTurnos aplicado = Permisos.restringirFiltro(JUAN, filtroPedido);
            assertEquals(JUAN.usuarioId(), aplicado.clienteId());
        }

        @Test
        @DisplayName("al peluquero se le fuerza su propia agenda, ignorando la que pidió")
        void peluquero() {
            FiltroTurnos aplicado = Permisos.restringirFiltro(MARTIN, filtroPedido);
            assertEquals(MARTIN.peluqueroId(), aplicado.peluqueroId());
        }

        @Test
        @DisplayName("al admin se le respeta el filtro tal cual")
        void admin() {
            assertSame(filtroPedido, Permisos.restringirFiltro(CARLA_ADMIN, filtroPedido));
        }

        @Test
        @DisplayName("un peluquero sin perfil recibe 403 en lugar de ver todos los turnos")
        void peluqueroSinPerfil() {
            SesionUsuario sinPerfil = new SesionUsuario(9, "X", "x@x.com", Rol.PELUQUERO, null);
            FiltroTurnos sinFiltros = new FiltroTurnos(null, null, null, null, null, null);
            assertNull(sinFiltros.peluqueroId());
            assertThrows(AccesoDenegadoException.class, () -> Permisos.restringirFiltro(sinPerfil, sinFiltros));
        }
    }

    @Test
    @DisplayName("requerirRol deja pasar a los roles permitidos y rechaza al resto con 403")
    void requerirRol() {
        assertDoesNotThrow(() -> Permisos.requerirRol(CARLA_ADMIN, Rol.ADMIN));
        assertDoesNotThrow(() -> Permisos.requerirRol(JUAN, Rol.ADMIN, Rol.CLIENTE));

        AccesoDenegadoException error = assertThrows(AccesoDenegadoException.class,
                () -> Permisos.requerirRol(JUAN, Rol.ADMIN));
        assertEquals(403, error.getStatus());
    }
}
