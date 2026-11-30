package ar.com.peluqueria.service;

import ar.com.peluqueria.dto.LoginRequest;
import ar.com.peluqueria.dto.RegistroRequest;
import ar.com.peluqueria.exception.AccesoDenegadoException;
import ar.com.peluqueria.exception.NoAutenticadoException;
import ar.com.peluqueria.model.Peluquero;
import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.model.Usuario;
import ar.com.peluqueria.repository.Jdbc;
import ar.com.peluqueria.repository.PeluqueroRepository;
import ar.com.peluqueria.repository.UsuarioRepository;
import ar.com.peluqueria.security.PasswordHasher;
import ar.com.peluqueria.security.SesionUsuario;
import ar.com.peluqueria.util.Validador;

import java.util.Optional;

import static ar.com.peluqueria.service.AuditoriaService.datos;

public class AuthService {

    private static final String CREDENCIALES_INVALIDAS = "Email o contraseña incorrectos.";

    private final UsuarioRepository usuarios;
    private final PeluqueroRepository peluqueros;
    private final PasswordHasher hasher;
    private final AuditoriaService auditoria;
    private final Jdbc jdbc;

    /**
     * Hash de una contraseña cualquiera. Si el email no existe, igual se verifica contra este hash
     * para que el login tarde lo mismo: así no se puede averiguar qué emails están registrados
     * midiendo el tiempo de respuesta.
     */
    private final String hashFicticio;

    public AuthService(UsuarioRepository usuarios, PeluqueroRepository peluqueros, PasswordHasher hasher,
                       AuditoriaService auditoria, Jdbc jdbc) {
        this.usuarios = usuarios;
        this.peluqueros = peluqueros;
        this.hasher = hasher;
        this.auditoria = auditoria;
        this.jdbc = jdbc;
        this.hashFicticio = hasher.hashear("contraseña-que-no-existe-1");
    }

    public SesionUsuario login(LoginRequest req) {
        new Validador()
                .requerido(req.email(), "email")
                .requerido(req.password(), "password")
                .validar();

        Optional<Usuario> usuario = usuarios.buscarPorEmail(UsuarioService.normalizarEmail(req.email()));
        String hash = usuario.flatMap(u -> usuarios.buscarPasswordHash(u.id())).orElse(hashFicticio);
        boolean passwordCorrecta = hasher.verificar(req.password(), hash);

        // Mismo mensaje para "no existe" y "contraseña incorrecta": no se revela cuál de las dos falló.
        if (usuario.isEmpty() || !passwordCorrecta) {
            throw new NoAutenticadoException(CREDENCIALES_INVALIDAS);
        }
        if (!usuario.get().activo()) {
            throw new AccesoDenegadoException("Tu cuenta está desactivada. Consultá con la peluquería.");
        }
        return armarSesion(usuario.get());
    }

    /** Registro público: siempre crea un CLIENTE (el rol nunca viene del request). */
    public SesionUsuario registrar(RegistroRequest req) {
        Validador validador = new Validador();
        UsuarioService.validarDatosPersonales(validador, req.nombre(), req.email(), req.telefono());
        UsuarioService.validarPassword(validador, req.password());
        validador.validar();

        return jdbc.enTransaccion(() -> {
            int id = usuarios.insertar(req.nombre().trim(), UsuarioService.normalizarEmail(req.email()),
                    hasher.hashear(req.password()), Validador.limpiar(req.telefono()), Rol.CLIENTE);
            SesionUsuario sesion = armarSesion(usuarios.buscarPorId(id).orElseThrow());
            auditoria.registrar(sesion, "REGISTRO", "USUARIO", id, datos("email", sesion.email()));
            return sesion;
        });
    }

    private SesionUsuario armarSesion(Usuario usuario) {
        Integer peluqueroId = usuario.rol() == Rol.PELUQUERO
                ? peluqueros.buscarPorUsuarioId(usuario.id()).map(Peluquero::id).orElse(null)
                : null;
        return new SesionUsuario(usuario.id(), usuario.nombre(), usuario.email(), usuario.rol(), peluqueroId);
    }
}
