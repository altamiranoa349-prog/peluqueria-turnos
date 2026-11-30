package ar.com.peluqueria.dto;

import java.util.List;

/** Formato único de error de la API: { "status": 400, "mensaje": "...", "detalles": ["..."] } */
public record ErrorResponse(int status, String mensaje, List<String> detalles) {
}
