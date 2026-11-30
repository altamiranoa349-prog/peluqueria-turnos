package ar.com.peluqueria.repository;

import ar.com.peluqueria.model.Servicio;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ServicioRepository {

    private static final String SELECT =
            "SELECT id, nombre, descripcion, duracion_minutos, precio, activo FROM servicios";

    private final Jdbc jdbc;

    public ServicioRepository(Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public List<Servicio> listar(boolean soloActivos) {
        Consulta consulta = new Consulta(SELECT)
                .filtrar(soloActivos ? Boolean.TRUE : null, "activo = ?")
                .agregar("ORDER BY nombre");
        return jdbc.lista(consulta.sql(), ServicioRepository::mapear, consulta.parametros());
    }

    public Optional<Servicio> buscarPorId(int id) {
        return jdbc.uno(SELECT + " WHERE id = ?", ServicioRepository::mapear, id);
    }

    public int insertar(String nombre, String descripcion, int duracionMinutos, BigDecimal precio, boolean activo) {
        return jdbc.insertar("""
                INSERT INTO servicios (nombre, descripcion, duracion_minutos, precio, activo)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id""", nombre, descripcion, duracionMinutos, precio, activo);
    }

    public void actualizar(int id, String nombre, String descripcion, int duracionMinutos,
                           BigDecimal precio, boolean activo) {
        jdbc.actualizar("""
                UPDATE servicios
                SET nombre = ?, descripcion = ?, duracion_minutos = ?, precio = ?, activo = ?
                WHERE id = ?""", nombre, descripcion, duracionMinutos, precio, activo, id);
    }

    public void eliminar(int id) {
        jdbc.actualizar("DELETE FROM servicios WHERE id = ?", id);
    }

    private static Servicio mapear(ResultSet rs) throws SQLException {
        return new Servicio(
                rs.getInt("id"),
                rs.getString("nombre"),
                rs.getString("descripcion"),
                rs.getInt("duracion_minutos"),
                rs.getBigDecimal("precio"),
                rs.getBoolean("activo"));
    }
}
