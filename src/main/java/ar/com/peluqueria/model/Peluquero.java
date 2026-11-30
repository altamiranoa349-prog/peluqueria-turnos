package ar.com.peluqueria.model;

import java.util.List;

/** Perfil profesional de un usuario con rol PELUQUERO, junto con sus datos personales y horarios. */
public record Peluquero(
        int id,
        int usuarioId,
        String nombre,
        String email,
        String telefono,
        String especialidad,
        boolean activo,
        List<HorarioTrabajo> horarios) {

    public Peluquero conHorarios(List<HorarioTrabajo> nuevosHorarios) {
        return new Peluquero(id, usuarioId, nombre, email, telefono, especialidad, activo, nuevosHorarios);
    }
}
