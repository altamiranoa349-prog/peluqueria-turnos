package ar.com.peluqueria.repository;

import ar.com.peluqueria.model.HorarioTrabajo;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class HorarioRepository {

    private static final String SELECT = "SELECT id, peluquero_id, dia_semana, hora_inicio, hora_fin FROM horarios_trabajo";
    private static final String ORDEN = " ORDER BY dia_semana, hora_inicio";

    private final Jdbc jdbc;

    public HorarioRepository(Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public List<HorarioTrabajo> porPeluquero(int peluqueroId) {
        return jdbc.lista(SELECT + " WHERE peluquero_id = ?" + ORDEN, HorarioRepository::mapear, peluqueroId);
    }

    public List<HorarioTrabajo> porPeluqueroYDia(int peluqueroId, int diaSemana) {
        return jdbc.lista(SELECT + " WHERE peluquero_id = ? AND dia_semana = ?" + ORDEN,
                HorarioRepository::mapear, peluqueroId, diaSemana);
    }

    /** Todos los horarios agrupados por peluquero, en UNA consulta (evita el problema N+1 al listar). */
    public Map<Integer, List<HorarioTrabajo>> todosPorPeluquero() {
        record Fila(int peluqueroId, HorarioTrabajo horario) {
        }
        return jdbc.lista(SELECT + ORDEN, rs -> new Fila(rs.getInt("peluquero_id"), mapear(rs)))
                .stream()
                .collect(Collectors.groupingBy(Fila::peluqueroId,
                        Collectors.mapping(Fila::horario, Collectors.toList())));
    }

    /** Reemplaza todas las franjas del peluquero (borra y vuelve a insertar) dentro de una transacción. */
    public void reemplazar(int peluqueroId, List<HorarioTrabajo> horarios) {
        jdbc.enTransaccion(() -> {
            jdbc.actualizar("DELETE FROM horarios_trabajo WHERE peluquero_id = ?", peluqueroId);
            for (HorarioTrabajo h : horarios) {
                jdbc.actualizar("""
                        INSERT INTO horarios_trabajo (peluquero_id, dia_semana, hora_inicio, hora_fin)
                        VALUES (?, ?, ?, ?)""", peluqueroId, h.diaSemana(), h.horaInicio(), h.horaFin());
            }
            return null;
        });
    }

    private static HorarioTrabajo mapear(ResultSet rs) throws SQLException {
        return new HorarioTrabajo(
                rs.getInt("id"),
                rs.getInt("dia_semana"),
                rs.getObject("hora_inicio", LocalTime.class),
                rs.getObject("hora_fin", LocalTime.class));
    }
}
