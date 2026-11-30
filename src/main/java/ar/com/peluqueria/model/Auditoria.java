package ar.com.peluqueria.model;

import com.google.gson.JsonElement;

import java.time.LocalDateTime;

/** Registro de auditoría: quién (usuario) hizo qué (acción) sobre qué (entidad) y cuándo. */
public record Auditoria(
        long id,
        Integer usuarioId,
        String usuarioNombre,
        String accion,
        String entidad,
        Integer entidadId,
        JsonElement detalle,
        LocalDateTime fecha) {
}
