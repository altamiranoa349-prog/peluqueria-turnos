package ar.com.peluqueria.service;

import ar.com.peluqueria.dto.UsuarioRequest;
import ar.com.peluqueria.exception.NoEncontradoException;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.model.Usuario;
import ar.com.peluqueria.repository.Jdbc;
import ar.com.peluqueria.repository.UsuarioRepository;
import ar.com.peluqueria.security.PasswordHasher;
import ar.com.peluqueria.security.Permisos;
import ar.com.peluqueria.security.SesionStore;
import ar.com.peluqueria.security.SesionUsuario;
import ar.com.peluqueria.util.Validador;

import java.util.List;
import java.util.Locale;

import static ar.com.peluqueria.service.AuditoriaService.datos;

/**
 * Gestión de usuarios (solo ADMIN). Regla de diseño: el rol PELUQUERO se asigna y se quita
 * únicamente desde PeluqueroService, así todo usuario PELUQUERO tiene siempre su perfil y horarios.
 */
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordHasher hasher;
    private final SesionStore sesiones;
    private final AuditoriaService auditoria;
    private final Jdbc jdbc;

    public UsuarioService(UsuarioRepository usuarios, PasswordHasher hasher, SesionStore sesiones,
                          AuditoriaService auditoria, Jdbc jdbc) {
        this.usuarios = usuarios;
        this.hasher = hasher;
        this.sesiones = sesiones;
        this.auditoria = auditoria;
        this.jdbc = jdbc;
    }

    public List<Usuario> listar(SesionUsuario actor, Rol rol, String busqueda) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        return usuarios.listar(rol, busqueda);
    }

    public Usuario obtener(SesionUsuario actor, int id) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        return buscar(id);
    }

    public Usuario crear(SesionUsuario actor, UsuarioRequest req) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        Validador validador = new Validador();
        validarDatosPersonales(validador, req.nombre(), req.email(), req.telefono());
        validarPassword(validador, req.password());
        validador.requerido(req.rol(), "rol")
                .regla(req.rol() != Rol.PELUQUERO, "Los peluqueros se dan de alta desde la sección Peluqueros.")
                .validar();

        return jdbc.enTransaccion(() -> {
            int id = usuarios.insertar(req.nombre().trim(), normalizarEmail(req.email()),
                    hasher.hashear(req.password()), Validador.limpiar(req.telefono()), req.rol());
            Usuario creado = buscar(id);
            auditoria.registrar(actor, "CREAR", "USUARIO", id, datos("email", creado.email(), "rol", creado.rol()));
            return creado;
        });
    }

    public Usuario actualizar(SesionUsuario actor, int id, UsuarioRequest req) {
        Permisos.requerirRol(actor, Rol.ADMIN);
        Usuario actual = buscar(id);
        boolean activo = req.activo() == null ? actual.activo() : req.activo();
        boolean esElMismo = actor.usuarioId() == id;

        Validador validador = new Validador();
        validarDatosPersonales(validador, req.nombre(), req.email(), req.telefono());
        if (req.password() != null) {
            validarPassword(validador, req.password());
        }
        validador.requerido(req.rol(), "rol")
                .regla((actual.rol() == Rol.PELUQUERO) == (req.rol() == Rol.PELUQUERO),
                        "El rol PELUQUERO se gestiona desde la sección Peluqueros.")
                .regla(!esElMismo || req.rol() == Rol.ADMIN, "No podés quitarte el rol de administrador.")
                .regla(!esElMismo || activo, "No podés desactivar tu propia cuenta.")
                .validar();

        Usuario actualizado = jdbc.enTransaccion(() -> {
            usuarios.actualizar(id, req.nombre().trim(), normalizarEmail(req.email()),
                    Validador.limpiar(req.telefono()), req.rol(), activo);
            if (req.password() != null) {
                usuarios.actualizarPassword(id, hasher.hashear(req.password()));
            }
            Usuario nuevo = buscar(id);
            auditoria.registrar(actor, "MODIFICAR", "USUARIO", id,
                    datos("antes", actual, "despues", nuevo, "cambioPassword", req.password() != null));
            return nuevo;
        });

        // Un cambio de permisos o de contraseña cierra las sesiones abiertas de ese usuario.
        if (actual.rol() != actualizado.rol() || !actualizado.activo() || req.password() != null) {
            sesiones.eliminarDeUsuario(id);
        }
        return actualizado;
    }

    private Usuario buscar(int id) {
        return usuarios.buscarPorId(id).orElseThrow(() -> new NoEncontradoException("Usuario no encontrado."));
    }

    // ---- Reglas compartidas con AuthService y PeluqueroService ----

    static void validarDatosPersonales(Validador validador, String nombre, String email, String telefono) {
        validador.requerido(nombre, "nombre").maxLongitud(nombre, 100, "nombre")
                .requerido(email, "email").email(email, "email").maxLongitud(email, 150, "email")
                .maxLongitud(telefono, 30, "telefono");
    }

    static void validarPassword(Validador validador, String password) {
        validador.requerido(password, "password");
        if (password != null) {
            boolean largoOk = password.length() >= 8 && password.length() <= 72;
            boolean tieneLetra = password.chars().anyMatch(Character::isLetter);
            boolean tieneNumero = password.chars().anyMatch(Character::isDigit);
            validador.regla(largoOk && tieneLetra && tieneNumero,
                    "La contraseña debe tener entre 8 y 72 caracteres e incluir letras y números.");
        }
    }

    static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
