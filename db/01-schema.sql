-- =====================================================================
--  Peluquería Río Cuarto - Esquema de base de datos (PostgreSQL 16)
--  Se ejecuta automáticamente al crear el contenedor de PostgreSQL
--  (docker-entrypoint-initdb.d ejecuta los .sql en orden alfabético).
-- =====================================================================

-- btree_gist permite combinar "=" sobre enteros con "&&" sobre rangos en
-- una misma restricción EXCLUDE (la usamos para impedir turnos superpuestos).
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------
-- USUARIOS: todas las personas que inician sesión, sin importar su rol.
-- ---------------------------------------------------------------------
CREATE TABLE usuarios (
    id             SERIAL       PRIMARY KEY,
    nombre         VARCHAR(100) NOT NULL,
    email          VARCHAR(150) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,          -- hash BCrypt (60 caracteres)
    telefono       VARCHAR(30),
    rol            VARCHAR(20)  NOT NULL DEFAULT 'CLIENTE',
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    actualizado_en TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT chk_usuarios_rol    CHECK (rol IN ('ADMIN', 'PELUQUERO', 'CLIENTE')),
    CONSTRAINT chk_usuarios_nombre CHECK (length(trim(nombre)) > 0),
    CONSTRAINT chk_usuarios_email  CHECK (email ~* '^[^@\s]+@[^@\s]+\.[^@\s]+$')
);

-- El email es único sin distinguir mayúsculas (Juan@x.com = juan@x.com).
CREATE UNIQUE INDEX ux_usuarios_email ON usuarios (lower(email));

-- ---------------------------------------------------------------------
-- SERVICIOS: lo que ofrece la peluquería (corte, color, etc.).
-- ---------------------------------------------------------------------
CREATE TABLE servicios (
    id               SERIAL        PRIMARY KEY,
    nombre           VARCHAR(100)  NOT NULL,
    descripcion      VARCHAR(500),
    duracion_minutos INTEGER       NOT NULL,
    precio           NUMERIC(10,2) NOT NULL,
    activo           BOOLEAN       NOT NULL DEFAULT TRUE,   -- baja lógica: no se borra si tiene turnos

    CONSTRAINT chk_servicios_duracion CHECK (duracion_minutos BETWEEN 5 AND 480
                                             AND duracion_minutos % 5 = 0),
    CONSTRAINT chk_servicios_precio   CHECK (precio >= 0)
);

CREATE UNIQUE INDEX ux_servicios_nombre ON servicios (lower(nombre));

-- ---------------------------------------------------------------------
-- PELUQUEROS: datos profesionales de un usuario con rol PELUQUERO.
-- Relación 1 a 1 con usuarios (usuario_id es UNIQUE).
-- ---------------------------------------------------------------------
CREATE TABLE peluqueros (
    id           SERIAL       PRIMARY KEY,
    usuario_id   INTEGER      NOT NULL UNIQUE
                 REFERENCES usuarios (id) ON DELETE RESTRICT,
    especialidad VARCHAR(150),
    activo       BOOLEAN      NOT NULL DEFAULT TRUE
);

-- ---------------------------------------------------------------------
-- HORARIOS_TRABAJO: franjas semanales de cada peluquero.
-- Un mismo día puede tener varias franjas (ej.: 9-13 y 16-20, horario cortado).
-- dia_semana sigue ISO 8601: 1 = lunes ... 7 = domingo (igual que java.time.DayOfWeek).
-- ---------------------------------------------------------------------
CREATE TABLE horarios_trabajo (
    id           SERIAL   PRIMARY KEY,
    peluquero_id INTEGER  NOT NULL REFERENCES peluqueros (id) ON DELETE CASCADE,
    dia_semana   SMALLINT NOT NULL,
    hora_inicio  TIME     NOT NULL,
    hora_fin     TIME     NOT NULL,

    CONSTRAINT chk_horarios_dia    CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT chk_horarios_rango  CHECK (hora_fin > hora_inicio),
    -- Las franjas de un mismo peluquero y día no pueden pisarse.
    -- Se anclan a una fecha fija para poder usar un rango de timestamps.
    CONSTRAINT ex_horarios_superpuestos EXCLUDE USING gist (
        peluquero_id WITH =,
        dia_semana   WITH =,
        tsrange(DATE '2000-01-01' + hora_inicio, DATE '2000-01-01' + hora_fin, '[)') WITH &&
    )
);

-- ---------------------------------------------------------------------
-- TURNOS: la reserva de un cliente con un peluquero para un servicio.
-- ---------------------------------------------------------------------
CREATE TABLE turnos (
    id             SERIAL        PRIMARY KEY,
    cliente_id     INTEGER       NOT NULL REFERENCES usuarios   (id) ON DELETE RESTRICT,
    peluquero_id   INTEGER       NOT NULL REFERENCES peluqueros (id) ON DELETE RESTRICT,
    servicio_id    INTEGER       NOT NULL REFERENCES servicios  (id) ON DELETE RESTRICT,
    inicio         TIMESTAMPTZ   NOT NULL,
    fin            TIMESTAMPTZ   NOT NULL,
    -- Precio "congelado" al reservar: si el servicio aumenta, el turno conserva su precio.
    precio         NUMERIC(10,2) NOT NULL,
    estado         VARCHAR(20)   NOT NULL DEFAULT 'PENDIENTE',
    notas          VARCHAR(500),
    creado_en      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    actualizado_en TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT chk_turnos_estado CHECK (estado IN ('PENDIENTE', 'COMPLETADO', 'CANCELADO')),
    CONSTRAINT chk_turnos_rango  CHECK (fin > inicio),
    CONSTRAINT chk_turnos_precio CHECK (precio >= 0),
    -- Red de seguridad contra condiciones de carrera: aunque dos pedidos lleguen
    -- a la vez y ambos pasen la validación en Java, la base rechaza el segundo.
    -- Los turnos cancelados liberan el horario, por eso quedan fuera (WHERE).
    CONSTRAINT ex_turnos_superpuestos EXCLUDE USING gist (
        peluquero_id WITH =,
        tstzrange(inicio, fin, '[)') WITH &&
    ) WHERE (estado <> 'CANCELADO')
);

-- Índices para los filtros más usados (por cliente, por fecha y por estado).
-- La búsqueda por peluquero + rango ya la cubre el índice GiST del EXCLUDE.
CREATE INDEX ix_turnos_cliente ON turnos (cliente_id, inicio);
CREATE INDEX ix_turnos_inicio  ON turnos (inicio);
CREATE INDEX ix_turnos_estado  ON turnos (estado);

-- ---------------------------------------------------------------------
-- AUDITORIA: registro inmutable de quién hizo qué y cuándo.
-- ---------------------------------------------------------------------
CREATE TABLE auditoria (
    id         BIGSERIAL   PRIMARY KEY,
    usuario_id INTEGER     REFERENCES usuarios (id) ON DELETE SET NULL,  -- NULL = sistema
    accion     VARCHAR(50) NOT NULL,     -- CREAR, MODIFICAR, CANCELAR, COMPLETAR, LOGIN...
    entidad    VARCHAR(50) NOT NULL,     -- TURNO, USUARIO, SERVICIO, PELUQUERO...
    entidad_id INTEGER,
    detalle    JSONB,                    -- datos relevantes del cambio (antes/después)
    fecha      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_auditoria_fecha   ON auditoria (fecha DESC);
CREATE INDEX ix_auditoria_entidad ON auditoria (entidad, entidad_id);
CREATE INDEX ix_auditoria_usuario ON auditoria (usuario_id);
