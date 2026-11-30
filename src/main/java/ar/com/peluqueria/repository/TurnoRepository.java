package ar.com.peluqueria.repository;

import ar.com.peluqueria.dto.FiltroTurnos;
import ar.com.peluqueria.model.EstadoTurno;
import ar.com.peluqueria.model.Intervalo;
import ar.com.peluqueria.model.Turno;
import ar.com.peluqueria.util.Fechas;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class TurnoRepository {

    /** Tope de filas por listado, para que un filtro muy amplio no traiga toda la tabla. */
    private static final int MAXIMO_RESULTADOS = 500;

    private static final String SELECT = """
            SELECT t.id, t.cliente_id, c.nombre AS cliente_nombre,
                   t.peluquero_id, up.nombre AS peluquero_nombre,
                   t.servicio_id, s.nombre AS servicio_nombre,
                   t.inicio, t.fin, t.precio, t.estado, t.notas
            FROM turnos t
            JOIN usuarios   c  ON c.id = t.cliente_id
            JOIN peluqueros p  ON p.id = t.peluquero_id
            JOIN usuarios   up ON up.id = p.usuario_id
            JOIN servicios  s  ON s.id = t.servicio_id""";

    private final Jdbc jdbc;

    public TurnoRepository(Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public List<Turno> listar(FiltroTurnos filtro) {
        Consulta consulta = new Consulta(SELECT)
                .filtrar(filtro.desde() == null ? null : Fechas.aBase(filtro.desde().atStartOfDay()), "t.inicio >= ?")
                .filtrar(filtro.hasta() == null ? null : Fechas.aBase(filtro.hasta().plusDays(1).atStartOfDay()), "t.inicio < ?")
                .filtrar(filtro.peluqueroId(), "t.peluquero_id = ?")
                .filtrar(filtro.clienteId(), "t.cliente_id = ?")
                .filtrar(filtro.estado(), "t.estado = ?")
                .filtrar(Jdbc.patronLike(filtro.busqueda()), "(c.nombre ILIKE ? OR s.nombre ILIKE ?)")
                .agregar("ORDER BY t.inicio LIMIT ?", MAXIMO_RESULTADOS);
        return jdbc.lista(consulta.sql(), TurnoRepository::mapear, consulta.parametros());
    }

    public Optional<Turno> buscarPorId(int id) {
        return jdbc.uno(SELECT + " WHERE t.id = ?", TurnoRepository::mapear, id);
    }

    /** Rangos ocupados (turnos no cancelados) de un peluquero en un día. */
    public List<Intervalo> ocupados(int peluqueroId, LocalDate fecha) {
        return jdbc.lista("""
                        SELECT inicio, fin
                        FROM turnos
                        WHERE peluquero_id = ?
                          AND estado <> 'CANCELADO'
                          AND inicio < ?
                          AND fin > ?
                        ORDER BY inicio""",
                rs -> new Intervalo(Fechas.leer(rs, "inicio"), Fechas.leer(rs, "fin")),
                peluqueroId,
                Fechas.aBase(fecha.plusDays(1).atStartOfDay()),
                Fechas.aBase(fecha.atStartOfDay()));
    }

    public int insertar(int clienteId, int peluqueroId, int servicioId, LocalDateTime inicio,
                        LocalDateTime fin, BigDecimal precio, String notas) {
        return jdbc.insertar("""
                        INSERT INTO turnos (cliente_id, peluquero_id, servicio_id, inicio, fin, precio, notas)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        RETURNING id""",
                clienteId, peluqueroId, servicioId, Fechas.aBase(inicio), Fechas.aBase(fin), precio, notas);
    }

    /**
     * Cambia el estado solo si el turno sigue en el estado esperado.
     * Si otra persona lo modificó en el medio, devuelve 0 (control de concurrencia optimista).
     */
    public int cambiarEstado(int id, EstadoTurno esperado, EstadoTurno nuevo) {
        return jdbc.actualizar("UPDATE turnos SET estado = ?, actualizado_en = now() WHERE id = ? AND estado = ?",
                nuevo, id, esperado);
    }

    private static Turno mapear(ResultSet rs) throws SQLException {
        return new Turno(
                rs.getInt("id"),
                rs.getInt("cliente_id"),
                rs.getString("cliente_nombre"),
                rs.getInt("peluquero_id"),
                rs.getString("peluquero_nombre"),
                rs.getInt("servicio_id"),
                rs.getString("servicio_nombre"),
                Fechas.leer(rs, "inicio"),
                Fechas.leer(rs, "fin"),
                rs.getBigDecimal("precio"),
                EstadoTurno.valueOf(rs.getString("estado")),
                rs.getString("notas"));
    }
}
