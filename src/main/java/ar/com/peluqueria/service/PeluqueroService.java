package ar.com.peluqueria.service;

import ar.com.peluqueria.dto.PeluqueroRequest;
import ar.com.peluqueria.exception.NoEncontradoException;
import ar.com.peluqueria.model.HorarioTrabajo;
import ar.com.peluqueria.model.Peluquero;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.repository.HorarioRepository;
import ar.com.peluqueria.repository.Jdbc;
import ar.com.peluqueria.repository.PeluqueroRepository;
import ar.com.peluqueria.repository.UsuarioRepository;
import ar.com.peluqueria.security.PasswordHasher;
import ar.com.peluqueria.security.Permisos;
import ar.com.peluqueria.security.SesionStore;
import ar.com.peluqueria.security.SesionUsuario;
import ar.com.peluqueria.util.Validador;

import java.util.List;
import java.util.Map;

import static ar.com.peluqueria.service.AuditoriaService.datos;

/** Alta, edición y baja de peluqueros: su usuario, su perfil y sus horarios se manejan juntos. */
public class PeluqueroService {

    private final PeluqueroRepository peluqueros;
    private final HorarioRepository horarios;
    private final UsuarioRepository usuarios;
    private final PasswordHasher hasher;
    private final SesionStore sesiones;
    private final AuditoriaService auditoria;
    private final Jdbc jdbc;

    public PeluqueroService(PeluqueroRepository peluqueros, HorarioRepository horarios, UsuarioRepository usuarios,
                            PasswordHasher hasher, SesionStore sesiones, AuditoriaService auditoria, Jdbc jdbc) {
        this.peluqueros = peluqueros;
        this.horarios = horarios;
        this.usuarios = usuarios;
        this.hasher = hasher;
        this.sesiones = sesiones;
        this.auditoria = auditoria;
        this.jdbc = jdbc;
    }

    /** Clientes y peluqueros ven solo los activos; el admin ve todos. */
    public List<Peluquero> listar(SesionUsuario actor) {
        Map<Integer, List<HorarioTrabajo>> horariosPorPeluquero = horarios.todosPorPeluquero();
        return peluqueros.listar(actor.rol() != Rol.ADMIN).stream()
                .map(p -> p.conHorarios(horariosPorPeluquero.getOrDefault(p.id(), List.of())))
                .toList();
    }

    public Peluquero obtener(int id) {
        Peluquero peluquero = peluqueros.buscarPorId(id)
                .orElseThrow(() -> new NoEncontradoException("Peluquero no encontrado."));
        return peluquero.conHorarios(horarios.porPeluquero(id));
    }

    public Peluquero crear(SesionUsuario actor, PeluqueroRequest req) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        Validador validador = new Validador();
        UsuarioService.validarDatosPersonales(validador, req.nombre(), req.email(), req.telefono());
        UsuarioService.validarPassword(validador, req.password());
        validarPerfil(validador, req);
        validador.validar();

        return jdbc.enTransaccion(() -> {
            int usuarioId = usuarios.insertar(req.nombre().trim(), UsuarioService.normalizarEmail(req.email()),
                    hasher.hashear(req.password()), Validador.limpiar(req.telefono()), Rol.PELUQUERO);
            int id = peluqueros.insertar(usuarioId, Validador.limpiar(req.especialidad()));
            if (req.activo() != null && !req.activo()) {
                peluqueros.actualizar(id, Validador.limpiar(req.especialidad()), false);
            }
            horarios.reemplazar(id, req.horarios() == null ? List.of() : req.horarios());
            Peluquero creado = obtener(id);
            auditoria.registrar(actor, "CREAR", "PELUQUERO", id, datos("peluquero", creado));
            return creado;
        });
    }

    public Peluquero actualizar(SesionUsuario actor, int id, PeluqueroRequest req) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        Peluquero actual = obtener(id);
        Validador validador = new Validador();
        UsuarioService.validarDatosPersonales(validador, req.nombre(), req.email(), req.telefono());
        if (req.password() != null) {
            UsuarioService.validarPassword(validador, req.password());
        }
        validarPerfil(validador, req);
        validador.validar();

        boolean activo = req.activo() == null ? actual.activo() : req.activo();
        Peluquero actualizado = jdbc.enTransaccion(() -> {
            usuarios.actualizarDatosPersonales(actual.usuarioId(), req.nombre().trim(),
                    UsuarioService.normalizarEmail(req.email()), Validador.limpiar(req.telefono()));
            if (req.password() != null) {
                usuarios.actualizarPassword(actual.usuarioId(), hasher.hashear(req.password()));
            }
            peluqueros.actualizar(id, Validador.limpiar(req.especialidad()), activo);
            if (req.horarios() != null) {
                horarios.reemplazar(id, req.horarios());
            }
            Peluquero nuevo = obtener(id);
            auditoria.registrar(actor, "MODIFICAR", "PELUQUERO", id, datos("antes", actual, "despues", nuevo));
            return nuevo;
        });

        if (req.password() != null) {
            sesiones.eliminarDeUsuario(actual.usuarioId());
        }
        return actualizado;
    }

    /**
     * Borra el perfil y su usuario. Si el peluquero ya tiene turnos, la base lo impide (409):
     * en ese caso corresponde desactivarlo para no perder el historial.
     */
    public void eliminar(SesionUsuario actor, int id) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        Peluquero actual = obtener(id);
        jdbc.enTransaccion(() -> {
            peluqueros.eliminar(id);
            usuarios.eliminar(actual.usuarioId());
            auditoria.registrar(actor, "ELIMINAR", "PELUQUERO", id, datos("peluquero", actual));
            return null;
        });
        sesiones.eliminarDeUsuario(actual.usuarioId());
    }

    private static void validarPerfil(Validador validador, PeluqueroRequest req) {
        validador.maxLongitud(req.especialidad(), 150, "especialidad");
        if (req.horarios() == null) {
            return;
        }
        for (HorarioTrabajo h : req.horarios()) {
            if (h == null) {
                validador.regla(false, "Hay una franja horaria vacía.");
                continue;
            }
            validador.regla(h.diaSemana() >= 1 && h.diaSemana() <= 7,
                    "El día de la semana debe estar entre 1 (lunes) y 7 (domingo).");
            validador.regla(h.horaInicio() != null && h.horaFin() != null && h.horaFin().isAfter(h.horaInicio()),
                    "Cada franja necesita hora de inicio y de fin, y el fin debe ser posterior al inicio.");
        }
    }
}
