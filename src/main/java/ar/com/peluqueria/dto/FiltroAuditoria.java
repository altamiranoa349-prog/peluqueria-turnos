package ar.com.peluqueria.dto;

import java.time.LocalDate;

public record FiltroAuditoria(
        String entidad,
        String accion,
        Integer usuarioId,
        LocalDate desde,
        LocalDate hasta,
        int limite) {
}
