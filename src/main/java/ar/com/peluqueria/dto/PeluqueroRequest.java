package ar.com.peluqueria.dto;

import ar.com.peluqueria.model.HorarioTrabajo;

import java.util.List;

/**
 * Alta o modificación de un peluquero: crea/edita su usuario y su perfil en una sola operación.
 * En la modificación, password es opcional y horarios = null deja los horarios como están.
 */
public record PeluqueroRequest(
        String nombre,
        String email,
        String password,
        String telefono,
        String especialidad,
        Boolean activo,
        List<HorarioTrabajo> horarios) {
}
