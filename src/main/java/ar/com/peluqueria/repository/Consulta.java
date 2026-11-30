package ar.com.peluqueria.repository;

import java.util.ArrayList;
import java.util.List;

/**
 * Arma un SELECT con filtros opcionales sin riesgo de inyección SQL:
 * solo se concatenan fragmentos fijos escritos en el código; los valores
 * que manda el usuario siempre viajan como parámetros "?".
 * <pre>
 * new Consulta("SELECT ... FROM turnos t")
 *     .filtrar(estado, "t.estado = ?")      // si estado es null, no agrega nada
 *     .agregar("ORDER BY t.inicio");
 * </pre>
 */
final class Consulta {

    private final StringBuilder sql;
    private final List<Object> parametros = new ArrayList<>();
    private boolean tieneWhere = false;

    Consulta(String select) {
        this.sql = new StringBuilder(select);
    }

    /**
     * Agrega la condición solo si el valor no es null (ni texto vacío).
     * Si la condición tiene varios "?", todos reciben el mismo valor
     * (útil para "nombre ILIKE ? OR email ILIKE ?").
     */
    Consulta filtrar(Object valor, String condicion) {
        if (valor == null || (valor instanceof String texto && texto.isBlank())) {
            return this;
        }
        sql.append(tieneWhere ? " AND " : " WHERE ").append(condicion);
        tieneWhere = true;
        long cantidad = condicion.chars().filter(c -> c == '?').count();
        for (int i = 0; i < cantidad; i++) {
            parametros.add(valor);
        }
        return this;
    }

    Consulta agregar(String fragmento, Object... valores) {
        sql.append(' ').append(fragmento);
        parametros.addAll(List.of(valores));
        return this;
    }

    String sql() {
        return sql.toString();
    }

    Object[] parametros() {
        return parametros.toArray();
    }
}
