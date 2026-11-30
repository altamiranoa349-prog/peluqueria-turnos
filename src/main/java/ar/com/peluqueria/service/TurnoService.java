package ar.com.peluqueria.service;

import ar.com.peluqueria.dto.FiltroTurnos;
import ar.com.peluqueria.dto.TurnoRequest;
import ar.com.peluqueria.exception.AccesoDenegadoException;
import ar.com.peluqueria.exception.ConflictoException;
import ar.com.peluqueria.exception.NoEncontradoException;
import ar.com.peluqueria.exception.ValidacionException;
import ar.com.peluqueria.model.EstadoTurno;
import ar.com.peluqueria.model.Peluquero;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.model.Servicio;
import ar.com.peluqueria.model.Turno;
import ar.com.peluqueria.model.Usuario;
import ar.com.peluqueria.repository.HorarioRepository;
import ar.com.peluqueria.repository.Jdbc;
import ar.com.peluqueria.repository.PeluqueroRepository;
import ar.com.peluqueria.repository.ServicioRepository;
import ar.com.peluqueria.repository.TurnoRepository;
import ar.com.peluqueria.repository.UsuarioRepository;
import ar.com.peluqueria.security.Permisos;
import ar.com.peluqueria.security.SesionUsuario;
import ar.com.peluqueria.util.Validador;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static ar.com.peluqueria.service.AuditoriaService.datos;

public class TurnoService {

    private final TurnoRepository turnos;
    private final ServicioRepository servicios;
    private final PeluqueroRepository peluqueros;
    private final HorarioRepository horarios;
    private final UsuarioRepository usuarios;
    private final AuditoriaService auditoria;
    private final Jdbc jdbc;
    private final Clock reloj;

    public TurnoService(TurnoRepository turnos, ServicioRepository servicios, PeluqueroRepository peluqueros,
                        HorarioRepository horarios, UsuarioRepository usuarios, AuditoriaService auditoria,
                        Jdbc jdbc, Clock reloj) {
        this.turnos = turnos;
        this.servicios = servicios;
        this.peluqueros = peluqueros;
        this.horarios = horarios;
        this.usuarios = usuarios;
        this.auditoria = auditoria;
        this.jdbc = jdbc;
        this.reloj = reloj;
    }

    /** El filtro se recorta según el rol: el cliente ve solo los suyos y el peluquero solo su agenda. */
    public List<Turno> listar(SesionUsuario actor, FiltroTurnos filtro) {
        if (filtro.desde() != null && filtro.hasta() != null && filtro.hasta().isBefore(filtro.desde())) {
            throw new ValidacionException("La fecha 'hasta' no puede ser anterior a 'desde'.");
        }
        return turnos.listar(Permisos.restringirFiltro(actor, filtro));
    }

    public Turno obtener(SesionUsuario actor, int id) {
        Turno turno = buscar(id);
        if (!Permisos.puedeVerTurno(actor, turno)) {
            throw new AccesoDenegadoException("No podés ver turnos de otras personas.");
        }
        return turno;
    }

    public Turno crear(SesionUsuario actor, TurnoRequest req) {
        if (!Permisos.puedeCrearTurno(actor)) {
            throw new AccesoDenegadoException("Solo los clientes y el administrador pueden reservar turnos.");
        }
        Validador validador = new Validador()
                .requerido(req.peluqueroId(), "peluqueroId")
                .requerido(req.servicioId(), "servicioId")
                .requerido(req.inicio(), "inicio")
                .maxLongitud(req.notas(), 500, "notas");
        if (actor.rol() == Rol.ADMIN) {
            validador.requerido(req.clienteId(), "clienteId");
        }
        validador.validar();

        // Un cliente siempre reserva para sí mismo: se ignora cualquier clienteId que mande.
        int clienteId = actor.rol() == Rol.CLIENTE ? actor.usuarioId() : clienteValido(req.clienteId()).id();
        Servicio servicio = servicios.buscarPorId(req.servicioId())
                .orElseThrow(() -> new NoEncontradoException("Servicio no encontrado."));
        Peluquero peluquero = peluqueros.buscarPorId(req.peluqueroId())
                .orElseThrow(() -> new NoEncontradoException("Peluquero no encontrado."));
        new Validador()
                .regla(servicio.activo(), "El servicio elegido ya no está disponible.")
                .regla(peluquero.activo(), "El peluquero elegido no está atendiendo.")
                .validar();

        LocalDateTime inicio = req.inicio().withSecond(0).withNano(0);
        LocalDateTime fin = inicio.plusMinutes(servicio.duracionMinutos());

        return jdbc.enTransaccion(() -> {
            ValidadorTurnos.validar(
                    inicio,
                    fin,
                    horarios.porPeluqueroYDia(peluquero.id(), inicio.getDayOfWeek().getValue()),
                    turnos.ocupados(peluquero.id(), inicio.toLocalDate()),
                    LocalDateTime.now(reloj));
            // Si dos personas reservan el mismo horario al mismo tiempo, ambas pasan la validación,
            // pero la restricción EXCLUDE de la base rechaza la segunda y se responde 409.
            int id = turnos.insertar(clienteId, peluquero.id(), servicio.id(), inicio, fin,
                    servicio.precio(), Validador.limpiar(req.notas()));
            Turno creado = buscar(id);
            auditoria.registrar(actor, "CREAR", "TURNO", id, datos(
                    "cliente", creado.clienteNombre(),
                    "peluquero", creado.peluqueroNombre(),
                    "servicio", creado.servicioNombre(),
                    "inicio", creado.inicio()));
            return creado;
        });
    }

    public Turno cancelar(SesionUsuario actor, int id) {
        Turno turno = buscar(id);
        if (!Permisos.puedeCancelarTurno(actor, turno)) {
            throw new AccesoDenegadoException("No podés cancelar turnos de otras personas.");
        }
        exigirPendiente(turno);
        if (actor.rol() == Rol.CLIENTE && !turno.inicio().isAfter(LocalDateTime.now(reloj))) {
            throw new ConflictoException("No podés cancelar un turno que ya empezó o ya pasó.");
        }
        return cambiarEstado(actor, turno, EstadoTurno.CANCELADO, "CANCELAR");
    }

    public Turno completar(SesionUsuario actor, int id) {
        Turno turno = buscar(id);
        if (!Permisos.puedeCompletarTurno(actor, turno)) {
            throw new AccesoDenegadoException("Solo el peluquero del turno o el administrador pueden completarlo.");
        }
        exigirPendiente(turno);
        if (turno.inicio().isAfter(LocalDateTime.now(reloj))) {
            throw new ConflictoException("No se puede completar un turno que todavía no empezó.");
        }
        return cambiarEstado(actor, turno, EstadoTurno.COMPLETADO, "COMPLETAR");
    }

    private Turno cambiarEstado(SesionUsuario actor, Turno turno, EstadoTurno nuevo, String accion) {
        return jdbc.enTransaccion(() -> {
            if (turnos.cambiarEstado(turno.id(), EstadoTurno.PENDIENTE, nuevo) == 0) {
                throw new ConflictoException("El turno fue modificado por otra persona. Actualizá la página.");
            }
            auditoria.registrar(actor, accion, "TURNO", turno.id(),
                    datos("estadoAnterior", turno.estado(), "estadoNuevo", nuevo));
            return buscar(turno.id());
        });
    }

    private static void exigirPendiente(Turno turno) {
        if (turno.estado() != EstadoTurno.PENDIENTE) {
            throw new ConflictoException("El turno ya está " + turno.estado().name().toLowerCase() + ".");
        }
    }

    private Usuario clienteValido(int clienteId) {
        Usuario cliente = usuarios.buscarPorId(clienteId)
                .orElseThrow(() -> new NoEncontradoException("Cliente no encontrado."));
        new Validador()
                .regla(cliente.rol() == Rol.CLIENTE && cliente.activo(), "El turno tiene que ser para un cliente activo.")
                .validar();
        return cliente;
    }

    private Turno buscar(int id) {
        return turnos.buscarPorId(id).orElseThrow(() -> new NoEncontradoException("Turno no encontrado."));
    }
}
