package ar.com.peluqueria.security;

import ar.com.peluqueria.dto.FiltroTurnos;
import ar.com.peluqueria.exception.AccesoDenegadoException;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.model.Turno;

import java.util.Objects;

/**
 * Todas las reglas de "quién puede hacer qué" en un solo lugar.
 * Son funciones puras (no tocan la base), así que se testean fácil con JUnit.
 */
public final class Permisos {

    private Permisos() {
    }

    /** Lanza 403 si el rol del usuario no está entre los permitidos. */
    public static void requerirRol(SesionUsuario usuario, Rol... permitidos) {
        for (Rol rol : permitidos) {
            if (usuario.rol() == rol) {
                return;
            }
        }
        throw new AccesoDenegadoException();
    }

    public static boolean puedeVerTurno(SesionUsuario usuario, Turno turno) {
        return switch (usuario.rol()) {
            case ADMIN -> true;
            case PELUQUERO -> Objects.equals(usuario.peluqueroId(), turno.peluqueroId());
            case CLIENTE -> usuario.usuarioId() == turno.clienteId();
        };
    }

    /** Reservan los clientes (para sí mismos) y el admin (para cualquier cliente, ej.: por teléfono). */
    public static boolean puedeCrearTurno(SesionUsuario usuario) {
        return usuario.rol() == Rol.CLIENTE || usuario.rol() == Rol.ADMIN;
    }

    /** Cancela quien puede ver el turno: el cliente dueño, su peluquero o el admin. */
    public static boolean puedeCancelarTurno(SesionUsuario usuario, Turno turno) {
        return puedeVerTurno(usuario, turno);
    }

    /** Completa solo el peluquero que lo atiende o el admin; nunca el cliente. */
    public static boolean puedeCompletarTurno(SesionUsuario usuario, Turno turno) {
        return usuario.rol() != Rol.CLIENTE && puedeVerTurno(usuario, turno);
    }

    /**
     * Fuerza el alcance del listado según el rol, ignorando lo que haya mandado el usuario:
     * un cliente solo ve sus turnos y un peluquero solo su agenda.
     */
    public static FiltroTurnos restringirFiltro(SesionUsuario usuario, FiltroTurnos filtro) {
        return switch (usuario.rol()) {
            case ADMIN -> filtro;
            case CLIENTE -> filtro.conCliente(usuario.usuarioId());
            case PELUQUERO -> {
                if (usuario.peluqueroId() == null) {
                    // Sin perfil de peluquero no hay agenda: nunca devolver "todos los turnos" por error.
                    throw new AccesoDenegadoException("Tu usuario no tiene un perfil de peluquero asociado.");
                }
                yield filtro.conPeluquero(usuario.peluqueroId());
            }
        };
    }
}
