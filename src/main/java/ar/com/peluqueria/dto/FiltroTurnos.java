package ar.com.peluqueria.dto;

import ar.com.peluqueria.model.EstadoTurno;

import java.time.LocalDate;

/** Filtros opcionales del listado de turnos. Los valores null no filtran. */
public record FiltroTurnos(
        LocalDate desde,
        LocalDate hasta,
        Integer peluqueroId,
        Integer clienteId,
        EstadoTurno estado,
        String busqueda) {

    public FiltroTurnos conPeluquero(Integer id) {
        return new FiltroTurnos(desde, hasta, id, clienteId, estado, busqueda);
    }

    public FiltroTurnos conCliente(Integer id) {
        return new FiltroTurnos(desde, hasta, peluqueroId, id, estado, busqueda);
    }
}
