# Diagrama entidad-relación

```mermaid
erDiagram
    USUARIOS ||--o| PELUQUEROS       : "es (si rol = PELUQUERO)"
    USUARIOS ||--o{ TURNOS           : "reserva (cliente)"
    PELUQUEROS ||--o{ TURNOS         : "atiende"
    SERVICIOS ||--o{ TURNOS          : "se presta en"
    PELUQUEROS ||--o{ HORARIOS_TRABAJO : "trabaja en"
    USUARIOS |o--o{ AUDITORIA        : "realiza"

    USUARIOS {
        int         id PK
        varchar     nombre
        varchar     email UK "único, sin distinguir mayúsculas"
        varchar     password_hash "BCrypt"
        varchar     telefono
        varchar     rol "ADMIN | PELUQUERO | CLIENTE"
        boolean     activo
        timestamptz creado_en
        timestamptz actualizado_en
    }

    PELUQUEROS {
        int     id PK
        int     usuario_id FK,UK
        varchar especialidad
        boolean activo
    }

    HORARIOS_TRABAJO {
        int      id PK
        int      peluquero_id FK
        smallint dia_semana "1 = lunes ... 7 = domingo"
        time     hora_inicio
        time     hora_fin
    }

    SERVICIOS {
        int     id PK
        varchar nombre UK
        varchar descripcion
        int     duracion_minutos
        numeric precio
        boolean activo
    }

    TURNOS {
        int         id PK
        int         cliente_id FK
        int         peluquero_id FK
        int         servicio_id FK
        timestamptz inicio
        timestamptz fin
        numeric     precio "congelado al reservar"
        varchar     estado "PENDIENTE | COMPLETADO | CANCELADO"
        varchar     notas
        timestamptz creado_en
        timestamptz actualizado_en
    }

    AUDITORIA {
        bigint      id PK
        int         usuario_id FK "NULL = sistema"
        varchar     accion
        varchar     entidad
        int         entidad_id
        jsonb       detalle
        timestamptz fecha
    }
```

## Restricciones destacadas

| Regla | Dónde se aplica |
|---|---|
| Un peluquero no puede tener dos turnos activos superpuestos | `EXCLUDE USING gist` en `turnos` (ignora los `CANCELADO`), además de la validación en Java |
| Las franjas horarias de un peluquero no se pisan dentro del mismo día | `EXCLUDE USING gist` en `horarios_trabajo` |
| Email único sin distinguir mayúsculas | índice único sobre `lower(email)` |
| Rol, estado, duración y precio válidos | `CHECK` en cada tabla |
| No se borran servicios, peluqueros ni clientes que tengan turnos | `ON DELETE RESTRICT` (se usa baja lógica con `activo = false`) |
| Al borrar un peluquero se borran sus horarios | `ON DELETE CASCADE` en `horarios_trabajo` |
| La auditoría sobrevive aunque se borre el usuario | `ON DELETE SET NULL` en `auditoria.usuario_id` |

## Por qué está normalizado así

- **Peluquero separado de Usuario (1 a 1):** los datos de login son iguales para todos los roles y solo el peluquero tiene especialidad y horarios. Así se evitan columnas que quedarían en `NULL` para clientes y admins.
- **Horarios en su propia tabla:** un peluquero tiene N franjas por semana, incluido el horario cortado (9-13 y 16-20).
- **El precio se copia en el turno:** no es redundancia. Es un dato histórico (lo que se cobró en ese momento) y no cambia si mañana aumenta el servicio.
- **`fin` se guarda en el turno:** podría calcularse a partir de la duración del servicio, pero guardarlo permite indexar el rango, aplicar el `EXCLUDE` y conservar el turno intacto si después cambia la duración.
