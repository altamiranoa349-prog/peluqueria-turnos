package ar.com.peluqueria.repository;

import ar.com.peluqueria.model.Peluquero;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Peluqueros junto con sus datos de usuario. Los horarios los carga HorarioRepository. */
public class PeluqueroRepository {

    private static final String SELECT = """
            SELECT p.id, p.usuario_id, u.nombre, u.email, u.telefono, p.especialidad, p.activo
            FROM peluqueros p
            JOIN usuarios u ON u.id = p.usuario_id""";

    private final Jdbc jdbc;

    public PeluqueroRepository(Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public List<Peluquero> listar(boolean soloActivos) {
        Consulta consulta = new Consulta(SELECT)
                .filtrar(soloActivos ? Boolean.TRUE : null, "p.activo = ?")
                .agregar("ORDER BY u.nombre");
        return jdbc.lista(consulta.sql(), PeluqueroRepository::mapear, consulta.parametros());
    }

    public Optional<Peluquero> buscarPorId(int id) {
        return jdbc.uno(SELECT + " WHERE p.id = ?", PeluqueroRepository::mapear, id);
    }

    public Optional<Peluquero> buscarPorUsuarioId(int usuarioId) {
        return jdbc.uno(SELECT + " WHERE p.usuario_id = ?", PeluqueroRepository::mapear, usuarioId);
    }

    public int insertar(int usuarioId, String especialidad) {
        return jdbc.insertar("INSERT INTO peluqueros (usuario_id, especialidad) VALUES (?, ?) RETURNING id",
                usuarioId, especialidad);
    }

    public void actualizar(int id, String especialidad, boolean activo) {
        jdbc.actualizar("UPDATE peluqueros SET especialidad = ?, activo = ? WHERE id = ?",
                especialidad, activo, id);
    }

    /** Sus horarios se borran solos (ON DELETE CASCADE). Si tiene turnos, la base lo impide (409). */
    public void eliminar(int id) {
        jdbc.actualizar("DELETE FROM peluqueros WHERE id = ?", id);
    }

    private static Peluquero mapear(ResultSet rs) throws SQLException {
        return new Peluquero(
                rs.getInt("id"),
                rs.getInt("usuario_id"),
                rs.getString("nombre"),
                rs.getString("email"),
                rs.getString("telefono"),
                rs.getString("especialidad"),
                rs.getBoolean("activo"),
                List.of());
    }
}
