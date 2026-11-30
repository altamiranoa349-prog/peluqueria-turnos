package ar.com.peluqueria.repository;

import ar.com.peluqueria.dto.FiltroAuditoria;
import ar.com.peluqueria.model.Auditoria;
import ar.com.peluqueria.util.Fechas;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class AuditoriaRepository {

    private static final String SELECT = """
            SELECT a.id, a.usuario_id, u.nombre AS usuario_nombre, a.accion, a.entidad,
                   a.entidad_id, a.detalle::text AS detalle, a.fecha
            FROM auditoria a
            LEFT JOIN usuarios u ON u.id = a.usuario_id""";

    private final Jdbc jdbc;

    public AuditoriaRepository(Jdbc jdbc) {
        this.jdbc = jdbc;
    }

    public void insertar(Integer usuarioId, String accion, String entidad, Integer entidadId, String detalleJson) {
        jdbc.actualizar("""
                INSERT INTO auditoria (usuario_id, accion, entidad, entidad_id, detalle)
                VALUES (?, ?, ?, ?, ?::jsonb)""", usuarioId, accion, entidad, entidadId, detalleJson);
    }

    public List<Auditoria> listar(FiltroAuditoria filtro) {
        Consulta consulta = new Consulta(SELECT)
                .filtrar(filtro.entidad(), "a.entidad = ?")
                .filtrar(filtro.accion(), "a.accion = ?")
                .filtrar(filtro.usuarioId(), "a.usuario_id = ?")
                .filtrar(filtro.desde() == null ? null : Fechas.aBase(filtro.desde().atStartOfDay()), "a.fecha >= ?")
                .filtrar(filtro.hasta() == null ? null : Fechas.aBase(filtro.hasta().plusDays(1).atStartOfDay()), "a.fecha < ?")
                .agregar("ORDER BY a.fecha DESC, a.id DESC LIMIT ?", filtro.limite());
        return jdbc.lista(consulta.sql(), AuditoriaRepository::mapear, consulta.parametros());
    }

    private static Auditoria mapear(ResultSet rs) throws SQLException {
        String detalle = rs.getString("detalle");
        return new Auditoria(
                rs.getLong("id"),
                rs.getObject("usuario_id", Integer.class),
                rs.getString("usuario_nombre"),
                rs.getString("accion"),
                rs.getString("entidad"),
                rs.getObject("entidad_id", Integer.class),
                detalle == null ? JsonNull.INSTANCE : JsonParser.parseString(detalle),
                Fechas.leer(rs, "fecha"));
    }
}
