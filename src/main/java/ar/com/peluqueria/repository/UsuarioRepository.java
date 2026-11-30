package ar.com.peluqueria.repository;

import ar.com.peluqueria.model.Rol;
import ar.com.peluqueria.model.Usuario;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class UsuarioRepository {

    private static final String SELECT = "SELECT id, nombre, email, telefono, rol, activo FROM usuarios";

    private final Jdbc jdbc;

    public UsuarioRepository(Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public List<Usuario> listar(Rol rol, String busqueda) {
        Consulta consulta = new Consulta(SELECT)
                .filtrar(rol, "rol = ?")
                .filtrar(Jdbc.patronLike(busqueda), "(nombre ILIKE ? OR email ILIKE ?)")
                .agregar("ORDER BY nombre");
        return jdbc.lista(consulta.sql(), UsuarioRepository::mapear, consulta.parametros());
    }

    public Optional<Usuario> buscarPorId(int id) {
        return jdbc.uno(SELECT + " WHERE id = ?", UsuarioRepository::mapear, id);
    }

    public Optional<Usuario> buscarPorEmail(String email) {
        return jdbc.uno(SELECT + " WHERE lower(email) = lower(?)", UsuarioRepository::mapear, email);
    }

    /** El hash se lee aparte y solo para el login: el modelo Usuario nunca lo transporta. */
    public Optional<String> buscarPasswordHash(int id) {
        return jdbc.uno("SELECT password_hash FROM usuarios WHERE id = ?", rs -> rs.getString(1), id);
    }

    public int insertar(String nombre, String email, String passwordHash, String telefono, Rol rol) {
        return jdbc.insertar("""
                INSERT INTO usuarios (nombre, email, password_hash, telefono, rol)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id""", nombre, email, passwordHash, telefono, rol);
    }

    public void actualizar(int id, String nombre, String email, String telefono, Rol rol, boolean activo) {
        jdbc.actualizar("""
                UPDATE usuarios
                SET nombre = ?, email = ?, telefono = ?, rol = ?, activo = ?, actualizado_en = now()
                WHERE id = ?""", nombre, email, telefono, rol, activo, id);
    }

    public void actualizarDatosPersonales(int id, String nombre, String email, String telefono) {
        jdbc.actualizar("""
                UPDATE usuarios
                SET nombre = ?, email = ?, telefono = ?, actualizado_en = now()
                WHERE id = ?""", nombre, email, telefono, id);
    }

    public void actualizarPassword(int id, String passwordHash) {
        jdbc.actualizar("UPDATE usuarios SET password_hash = ?, actualizado_en = now() WHERE id = ?",
                passwordHash, id);
    }

    public void eliminar(int id) {
        jdbc.actualizar("DELETE FROM usuarios WHERE id = ?", id);
    }

    private static Usuario mapear(ResultSet rs) throws SQLException {
        return new Usuario(
                rs.getInt("id"),
                rs.getString("nombre"),
                rs.getString("email"),
                rs.getString("telefono"),
                Rol.valueOf(rs.getString("rol")),
                rs.getBoolean("activo"));
    }
}
