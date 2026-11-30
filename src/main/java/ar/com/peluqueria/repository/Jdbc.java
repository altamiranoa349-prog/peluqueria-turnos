package ar.com.peluqueria.repository;

import ar.com.peluqueria.exception.ConflictoException;
import ar.com.peluqueria.exception.ValidacionException;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Envoltorio mínimo sobre JDBC puro (parecido a JdbcTemplate de Spring):
 * <ul>
 *   <li>Siempre usa PreparedStatement con parámetros "?": los valores nunca se concatenan
 *       al SQL, así que no hay inyección SQL posible.</li>
 *   <li>Abre y cierra las conexiones del pool (try-with-resources).</li>
 *   <li>Traduce los errores de PostgreSQL a errores de la API (409, 400) con mensajes claros.</li>
 *   <li>Permite agrupar varias operaciones en una transacción.</li>
 * </ul>
 */
public class Jdbc {

    /** Convierte la fila actual de un ResultSet en un objeto. */
    @FunctionalInterface
    public interface Mapeador<T> {
        T mapear(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    private interface TrabajoConConexion<T> {
        T ejecutar(Connection conexion) throws SQLException;
    }

    /** Mensajes en castellano para las restricciones definidas en db/01-schema.sql. */
    private static final Map<String, String> MENSAJES_RESTRICCIONES = Map.of(
            "ex_turnos_superpuestos", "El peluquero ya tiene un turno en ese horario.",
            "ex_horarios_superpuestos", "Hay franjas horarias superpuestas en un mismo día.",
            "ux_usuarios_email", "Ya existe un usuario con ese email.",
            "ux_servicios_nombre", "Ya existe un servicio con ese nombre.",
            "turnos_servicio_id_fkey", "El servicio tiene turnos registrados: desactivalo en lugar de eliminarlo.",
            "turnos_peluquero_id_fkey", "El peluquero tiene turnos registrados: desactivalo en lugar de eliminarlo.",
            "turnos_cliente_id_fkey", "El usuario tiene turnos registrados: desactivalo en lugar de eliminarlo.");

    private final DataSource dataSource;

    /**
     * Conexión de la transacción en curso. Spark atiende cada request en su propio hilo,
     * así que guardarla por hilo hace que todos los repositorios usados dentro de
     * enTransaccion(...) compartan la misma conexión sin tener que pasarla como parámetro.
     */
    private final ThreadLocal<Connection> transaccionActual = new ThreadLocal<>();

    public Jdbc(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public <T> List<T> lista(String sql, Mapeador<T> mapeador, Object... parametros) {
        return conConexion(conexion -> {
            try (PreparedStatement ps = preparar(conexion, sql, parametros);
                 ResultSet rs = ps.executeQuery()) {
                List<T> resultado = new ArrayList<>();
                while (rs.next()) {
                    resultado.add(mapeador.mapear(rs));
                }
                return resultado;
            }
        });
    }

    public <T> Optional<T> uno(String sql, Mapeador<T> mapeador, Object... parametros) {
        List<T> resultado = lista(sql, mapeador, parametros);
        return resultado.isEmpty() ? Optional.empty() : Optional.of(resultado.get(0));
    }

    /** INSERT/UPDATE/DELETE. Devuelve la cantidad de filas afectadas. */
    public int actualizar(String sql, Object... parametros) {
        return conConexion(conexion -> {
            try (PreparedStatement ps = preparar(conexion, sql, parametros)) {
                return ps.executeUpdate();
            }
        });
    }

    /** Para "INSERT ... RETURNING id": devuelve el id generado. */
    public int insertar(String sql, Object... parametros) {
        return uno(sql, rs -> rs.getInt(1), parametros)
                .orElseThrow(() -> new IllegalStateException("El INSERT no devolvió un id"));
    }

    /**
     * Ejecuta el trabajo en una transacción: si algo lanza una excepción, se deshace todo (rollback).
     * Si ya hay una transacción abierta en este hilo, se suma a ella.
     */
    public <T> T enTransaccion(Supplier<T> trabajo) {
        if (transaccionActual.get() != null) {
            return trabajo.get();
        }
        try (Connection conexion = dataSource.getConnection()) {
            conexion.setAutoCommit(false);
            transaccionActual.set(conexion);
            try {
                T resultado = trabajo.get();
                conexion.commit();
                return resultado;
            } catch (RuntimeException e) {
                conexion.rollback();
                throw e;
            } finally {
                transaccionActual.remove();
                conexion.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw traducir(e);
        }
    }

    /** Arma un patrón para ILIKE escapando los comodines que haya escrito el usuario. */
    public static String patronLike(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String escapado = texto.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escapado + "%";
    }

    private <T> T conConexion(TrabajoConConexion<T> trabajo) {
        try {
            Connection deTransaccion = transaccionActual.get();
            if (deTransaccion != null) {
                return trabajo.ejecutar(deTransaccion);
            }
            try (Connection conexion = dataSource.getConnection()) {
                return trabajo.ejecutar(conexion);
            }
        } catch (SQLException e) {
            throw traducir(e);
        }
    }

    private static PreparedStatement preparar(Connection conexion, String sql, Object[] parametros) throws SQLException {
        PreparedStatement ps = conexion.prepareStatement(sql);
        try {
            for (int i = 0; i < parametros.length; i++) {
                Object valor = parametros[i];
                // Los enums se guardan por nombre (columnas VARCHAR con CHECK)
                ps.setObject(i + 1, valor instanceof Enum<?> e ? e.name() : valor);
            }
            return ps;
        } catch (SQLException e) {
            ps.close();
            throw e;
        }
    }

    /** Convierte los errores de restricciones de PostgreSQL en errores entendibles por el usuario. */
    private static RuntimeException traducir(SQLException e) {
        String restriccion = null;
        if (e instanceof PSQLException psql) {
            ServerErrorMessage detalle = psql.getServerErrorMessage();
            restriccion = detalle == null ? null : detalle.getConstraint();
        }
        String mensaje = restriccion == null ? null : MENSAJES_RESTRICCIONES.get(restriccion);
        String codigo = e.getSQLState() == null ? "" : e.getSQLState();

        return switch (codigo) {
            // exclusion_violation, unique_violation
            case "23P01", "23505" -> new ConflictoException(
                    mensaje != null ? mensaje : "El dato ya existe o se superpone con otro registro.");
            // foreign_key_violation
            case "23503" -> new ConflictoException(
                    mensaje != null ? mensaje : "No se puede completar la operación porque hay datos relacionados.");
            // check_violation, not_null_violation, string_data_right_truncation, numeric_value_out_of_range
            case "23514", "23502", "22001", "22003" -> new ValidacionException(
                    "Algún dato no cumple las reglas del sistema" + (restriccion != null ? " (" + restriccion + ")." : "."));
            default -> new IllegalStateException("Error de acceso a datos", e);
        };
    }
}
