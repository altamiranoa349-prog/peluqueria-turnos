package ar.com.peluqueria.util;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * La peluquería está en un solo lugar, así que la API trabaja con hora local de Río Cuarto
 * (LocalDateTime) y la base guarda TIMESTAMPTZ. Esta clase es el único punto de conversión.
 */
public final class Fechas {

    public static final ZoneId ZONA = ZoneId.of("America/Argentina/Cordoba");

    private Fechas() {
    }

    public static OffsetDateTime aBase(LocalDateTime fechaLocal) {
        return fechaLocal == null ? null : fechaLocal.atZone(ZONA).toOffsetDateTime();
    }

    public static LocalDateTime leer(ResultSet rs, String columna) throws SQLException {
        OffsetDateTime valor = rs.getObject(columna, OffsetDateTime.class);
        return valor == null ? null : valor.atZoneSameInstant(ZONA).toLocalDateTime();
    }
}
