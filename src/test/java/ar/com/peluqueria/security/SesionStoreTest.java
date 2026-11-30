package ar.com.peluqueria.security;

import ar.com.peluqueria.model.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Sesiones")
class SesionStoreTest {

    private static final Duration INACTIVIDAD = Duration.ofMinutes(30);
    private static final SesionUsuario JUAN = new SesionUsuario(4, "Juan", "juan@x.com", Rol.CLIENTE, null);

    private RelojManual reloj;
    private SesionStore sesiones;

    @BeforeEach
    void preparar() {
        reloj = new RelojManual();
        sesiones = new SesionStore(INACTIVIDAD, reloj);
    }

    @Test
    @DisplayName("una sesión recién creada se encuentra con su token")
    void creaYBusca() {
        String token = sesiones.crear(JUAN);
        assertEquals(JUAN, sesiones.buscar(token).orElseThrow());
    }

    @Test
    @DisplayName("cada sesión recibe un token distinto y largo (no adivinable)")
    void tokensDistintos() {
        String uno = sesiones.crear(JUAN);
        String otro = sesiones.crear(JUAN);
        assertNotEquals(uno, otro);
        assertEquals(43, uno.length(), "32 bytes aleatorios en Base64 URL sin relleno = 43 caracteres");
    }

    @Test
    @DisplayName("vence después del tiempo de inactividad")
    void venceSinActividad() {
        String token = sesiones.crear(JUAN);
        reloj.avanzar(INACTIVIDAD.plusSeconds(1));
        assertTrue(sesiones.buscar(token).isEmpty());
    }

    @Test
    @DisplayName("cada uso renueva el vencimiento")
    void laActividadRenueva() {
        String token = sesiones.crear(JUAN);
        reloj.avanzar(Duration.ofMinutes(20));
        assertTrue(sesiones.buscar(token).isPresent());
        reloj.avanzar(Duration.ofMinutes(20)); // 40 min desde que se creó, pero solo 20 desde el último uso
        assertTrue(sesiones.buscar(token).isPresent());
    }

    @Test
    @DisplayName("cerrar sesión invalida el token")
    void eliminar() {
        String token = sesiones.crear(JUAN);
        sesiones.eliminar(token);
        assertTrue(sesiones.buscar(token).isEmpty());
    }

    @Test
    @DisplayName("al desactivar un usuario se cierran todas sus sesiones (y solo las suyas)")
    void eliminarDeUsuario() {
        String celular = sesiones.crear(JUAN);
        String compu = sesiones.crear(JUAN);
        String deSofia = sesiones.crear(new SesionUsuario(5, "Sofía", "sofia@x.com", Rol.CLIENTE, null));

        sesiones.eliminarDeUsuario(JUAN.usuarioId());

        assertTrue(sesiones.buscar(celular).isEmpty());
        assertTrue(sesiones.buscar(compu).isEmpty());
        assertTrue(sesiones.buscar(deSofia).isPresent());
    }

    @Test
    @DisplayName("un token inexistente o nulo no encuentra nada")
    void tokenInvalido() {
        assertTrue(sesiones.buscar(null).isEmpty());
        assertTrue(sesiones.buscar("inventado").isEmpty());
    }

    /** Reloj que se adelanta a mano: permite probar vencimientos sin esperar de verdad. */
    private static final class RelojManual extends Clock {
        private Instant ahora = Instant.parse("2026-12-01T12:00:00Z");

        void avanzar(Duration tiempo) {
            ahora = ahora.plus(tiempo);
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }
    }
}
