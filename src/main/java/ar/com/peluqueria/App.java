package ar.com.peluqueria;

import ar.com.peluqueria.config.AppConfig;
import ar.com.peluqueria.config.Database;
import ar.com.peluqueria.controller.AuditoriaController;
import ar.com.peluqueria.controller.AuthController;
import ar.com.peluqueria.controller.PeluqueroController;
import ar.com.peluqueria.controller.ServicioController;
import ar.com.peluqueria.controller.TurnoController;
import ar.com.peluqueria.controller.UsuarioController;
import ar.com.peluqueria.exception.ManejadorErrores;
import ar.com.peluqueria.repository.AuditoriaRepository;
import ar.com.peluqueria.repository.HorarioRepository;
import ar.com.peluqueria.repository.Jdbc;
import ar.com.peluqueria.repository.PeluqueroRepository;
import ar.com.peluqueria.repository.ServicioRepository;
import ar.com.peluqueria.repository.TurnoRepository;
import ar.com.peluqueria.repository.UsuarioRepository;
import ar.com.peluqueria.security.AuthFilter;
import ar.com.peluqueria.security.CookieSesion;
import ar.com.peluqueria.security.PasswordHasher;
import ar.com.peluqueria.security.SesionStore;
import ar.com.peluqueria.service.AuditoriaService;
import ar.com.peluqueria.service.AuthService;
import ar.com.peluqueria.service.DisponibilidadService;
import ar.com.peluqueria.service.PeluqueroService;
import ar.com.peluqueria.service.ServicioService;
import ar.com.peluqueria.service.TurnoService;
import ar.com.peluqueria.service.UsuarioService;
import ar.com.peluqueria.util.Fechas;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

import static ar.com.peluqueria.util.JsonUtil.RESPUESTA;
import static spark.Spark.awaitInitialization;
import static spark.Spark.before;
import static spark.Spark.get;
import static spark.Spark.port;
import static spark.Spark.staticFiles;
import static spark.Spark.stop;

/**
 * Punto de entrada. Arma todas las dependencias "a mano" (inyección por constructor, sin framework)
 * y registra las rutas. Leyendo este archivo se ve cómo se conectan todas las capas:
 * controller -> service -> repository -> base de datos.
 */
public final class App {

    private static final Logger log = LoggerFactory.getLogger(App.class);

    private App() {
    }

    public static void main(String[] args) {
        AppConfig config = AppConfig.desdeEntorno();
        log.info("Iniciando con {}", config);

        HikariDataSource dataSource = Database.crearPool(config);
        Jdbc jdbc = new Jdbc(dataSource);
        Clock reloj = Clock.system(Fechas.ZONA);

        // Repositorios
        UsuarioRepository usuarioRepo = new UsuarioRepository(jdbc);
        ServicioRepository servicioRepo = new ServicioRepository(jdbc);
        PeluqueroRepository peluqueroRepo = new PeluqueroRepository(jdbc);
        HorarioRepository horarioRepo = new HorarioRepository(jdbc);
        TurnoRepository turnoRepo = new TurnoRepository(jdbc);
        AuditoriaRepository auditoriaRepo = new AuditoriaRepository(jdbc);

        // Seguridad
        PasswordHasher hasher = new PasswordHasher();
        SesionStore sesiones = new SesionStore(Duration.ofMinutes(config.minutosSesion()), reloj);
        CookieSesion cookie = new CookieSesion(config.cookieSegura());

        // Servicios (lógica de negocio)
        AuditoriaService auditoria = new AuditoriaService(auditoriaRepo);
        AuthService auth = new AuthService(usuarioRepo, peluqueroRepo, hasher, auditoria, jdbc);
        UsuarioService usuarioService = new UsuarioService(usuarioRepo, hasher, sesiones, auditoria, jdbc);
        ServicioService servicioService = new ServicioService(servicioRepo, auditoria, jdbc);
        PeluqueroService peluqueroService = new PeluqueroService(
                peluqueroRepo, horarioRepo, usuarioRepo, hasher, sesiones, auditoria, jdbc);
        TurnoService turnoService = new TurnoService(
                turnoRepo, servicioRepo, peluqueroRepo, horarioRepo, usuarioRepo, auditoria, jdbc, reloj);
        DisponibilidadService disponibilidad = new DisponibilidadService(
                peluqueroRepo, servicioRepo, horarioRepo, turnoRepo, reloj);

        // Servidor HTTP
        port(config.puerto());
        if (config.directorioEstatico() != null) {
            staticFiles.externalLocation(config.directorioEstatico());  // desarrollo: sin recompilar
        } else {
            staticFiles.location("/public");                            // frontend empaquetado en el JAR
        }
        staticFiles.headers(Map.of(
                // CSP: el navegador solo ejecuta scripts y estilos servidos por esta app
                // (nada inline ni de otros dominios). Es una segunda barrera contra XSS.
                "Content-Security-Policy", "default-src 'self'; img-src 'self' data:; style-src 'self'; "
                        + "script-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'",
                "X-Content-Type-Options", "nosniff",
                "X-Frame-Options", "DENY",
                "Referrer-Policy", "same-origin"));

        ManejadorErrores.registrar();

        before("/api/*", (req, res) -> {
            res.type("application/json; charset=utf-8");
            res.header("X-Content-Type-Options", "nosniff");
            res.header("Cache-Control", "no-store");    // respuestas con datos personales: no cachear
        });
        before("/api/*", new AuthFilter(sesiones, cookie));

        // Para el healthcheck de Docker: responde OK solo si la base está accesible.
        get("/api/salud", (req, res) -> {
            jdbc.uno("SELECT 1", rs -> rs.getInt(1));
            return Map.of("estado", "ok");
        }, RESPUESTA);

        new AuthController(auth, sesiones, cookie).registrarRutas();
        new UsuarioController(usuarioService).registrarRutas();
        new ServicioController(servicioService).registrarRutas();
        new PeluqueroController(peluqueroService).registrarRutas();
        new TurnoController(turnoService, disponibilidad).registrarRutas();
        new AuditoriaController(auditoria).registrarRutas();

        awaitInitialization();
        log.info("Servidor listo en http://localhost:{}", config.puerto());

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            stop();
            dataSource.close();
        }));
    }
}
