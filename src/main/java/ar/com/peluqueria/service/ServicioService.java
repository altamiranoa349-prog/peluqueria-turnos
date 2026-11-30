package ar.com.peluqueria.service;

import ar.com.peluqueria.dto.ServicioRequest;
import ar.com.peluqueria.exception.NoEncontradoException;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.model.Servicio;
import ar.com.peluqueria.repository.Jdbc;
import ar.com.peluqueria.repository.ServicioRepository;
import ar.com.peluqueria.security.Permisos;
import ar.com.peluqueria.security.SesionUsuario;
import ar.com.peluqueria.util.Validador;

import java.math.BigDecimal;
import java.util.List;

import static ar.com.peluqueria.service.AuditoriaService.datos;

public class ServicioService {

    private static final BigDecimal PRECIO_MAXIMO = new BigDecimal("99999999.99"); // NUMERIC(10,2)

    private final ServicioRepository servicios;
    private final AuditoriaService auditoria;
    private final Jdbc jdbc;

    public ServicioService(ServicioRepository servicios, AuditoriaService auditoria, Jdbc jdbc) {
        this.servicios = servicios;
        this.auditoria = auditoria;
        this.jdbc = jdbc;
    }

    /** Clientes y peluqueros ven solo los servicios activos; el admin puede pedir también los inactivos. */
    public List<Servicio> listar(SesionUsuario actor, boolean incluirInactivos) {
        boolean soloActivos = actor.rol() != Rol.ADMIN || !incluirInactivos;
        return servicios.listar(soloActivos);
    }

    public Servicio obtener(int id) {
        return servicios.buscarPorId(id).orElseThrow(() -> new NoEncontradoException("Servicio no encontrado."));
    }

    public Servicio crear(SesionUsuario actor, ServicioRequest req) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        validar(req);
        boolean activo = req.activo() == null || req.activo();
        return jdbc.enTransaccion(() -> {
            int id = servicios.insertar(req.nombre().trim(), Validador.limpiar(req.descripcion()),
                    req.duracionMinutos(), req.precio(), activo);
            Servicio creado = obtener(id);
            auditoria.registrar(actor, "CREAR", "SERVICIO", id, datos("servicio", creado));
            return creado;
        });
    }

    public Servicio actualizar(SesionUsuario actor, int id, ServicioRequest req) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        Servicio actual = obtener(id);
        validar(req);
        boolean activo = req.activo() == null ? actual.activo() : req.activo();
        return jdbc.enTransaccion(() -> {
            servicios.actualizar(id, req.nombre().trim(), Validador.limpiar(req.descripcion()),
                    req.duracionMinutos(), req.precio(), activo);
            Servicio nuevo = obtener(id);
            auditoria.registrar(actor, "MODIFICAR", "SERVICIO", id, datos("antes", actual, "despues", nuevo));
            return nuevo;
        });
    }

    /** Si el servicio ya tiene turnos, la base lo impide (409) y se sugiere desactivarlo. */
    public void eliminar(SesionUsuario actor, int id) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        Servicio actual = obtener(id);
        jdbc.enTransaccion(() -> {
            servicios.eliminar(id);
            auditoria.registrar(actor, "ELIMINAR", "SERVICIO", id, datos("servicio", actual));
            return null;
        });
    }

    private static void validar(ServicioRequest req) {
        Integer duracion = req.duracionMinutos();
        BigDecimal precio = req.precio();
        new Validador()
                .requerido(req.nombre(), "nombre").maxLongitud(req.nombre(), 100, "nombre")
                .maxLongitud(req.descripcion(), 500, "descripcion")
                .requerido(duracion, "duracionMinutos")
                .regla(duracion == null || (duracion >= 5 && duracion <= 480 && duracion % 5 == 0),
                        "La duración debe estar entre 5 y 480 minutos, en múltiplos de 5.")
                .requerido(precio, "precio")
                .regla(precio == null || (precio.signum() >= 0 && precio.compareTo(PRECIO_MAXIMO) <= 0
                                && precio.scale() <= 2),
                        "El precio debe ser un número positivo con hasta 2 decimales.")
                .validar();
    }
}
