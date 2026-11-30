-- =====================================================================
--  Datos de prueba
--  Las contraseñas se hashean acá mismo con BCrypt (pgcrypto, costo 10),
--  así no queda ningún hash "mágico" pegado en el script.
--  Los turnos se generan relativos a la fecha actual: siempre hay turnos
--  la semana que viene (pendientes) y la semana pasada (historial).
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ---------------------------------------------------------------------
-- Usuarios (ver tabla de usuarios de prueba en el README)
-- ---------------------------------------------------------------------
INSERT INTO usuarios (nombre, email, password_hash, telefono, rol) VALUES
    ('Carla Gómez',      'admin@peluqueria.com',  crypt('Admin123!',     gen_salt('bf', 10)), '358 400-1000', 'ADMIN'),
    ('Martín Sosa',      'martin@peluqueria.com', crypt('Peluquero123!', gen_salt('bf', 10)), '358 400-2001', 'PELUQUERO'),
    ('Lucía Fernández',  'lucia@peluqueria.com',  crypt('Peluquero123!', gen_salt('bf', 10)), '358 400-2002', 'PELUQUERO'),
    ('Juan Pérez',       'juan@mail.com',         crypt('Cliente123!',   gen_salt('bf', 10)), '358 512-3344', 'CLIENTE'),
    ('Sofía Rodríguez',  'sofia@mail.com',        crypt('Cliente123!',   gen_salt('bf', 10)), '358 598-7766', 'CLIENTE');

-- ---------------------------------------------------------------------
-- Servicios
-- ---------------------------------------------------------------------
INSERT INTO servicios (nombre, descripcion, duracion_minutos, precio) VALUES
    ('Corte de cabello', 'Corte clásico o moderno, incluye lavado.',  30,  8000.00),
    ('Corte y barba',    'Corte de cabello más perfilado de barba.',  45, 11000.00),
    ('Barba',            'Perfilado y arreglo de barba con navaja.',  20,  5000.00),
    ('Brushing',         'Lavado y peinado con secador.',             40,  9000.00),
    ('Coloración',       'Tintura completa, incluye lavado.',         90, 25000.00),
    ('Mechas',           'Mechas o reflejos con papel.',             120, 35000.00);

-- ---------------------------------------------------------------------
-- Peluqueros (1 a 1 con su usuario)
-- ---------------------------------------------------------------------
INSERT INTO peluqueros (usuario_id, especialidad)
SELECT id, 'Cortes masculinos y barbería' FROM usuarios WHERE email = 'martin@peluqueria.com';

INSERT INTO peluqueros (usuario_id, especialidad)
SELECT id, 'Color, mechas y peinados' FROM usuarios WHERE email = 'lucia@peluqueria.com';

-- ---------------------------------------------------------------------
-- Horarios de trabajo
--   Martín: martes a sábado, horario cortado 9-13 y 16-20.
--   Lucía:  lunes a viernes, corrido 10-18.
-- ---------------------------------------------------------------------
INSERT INTO horarios_trabajo (peluquero_id, dia_semana, hora_inicio, hora_fin)
SELECT p.id, d.dia, f.inicio, f.fin
FROM peluqueros p
JOIN usuarios u ON u.id = p.usuario_id AND u.email = 'martin@peluqueria.com'
CROSS JOIN generate_series(2, 6) AS d(dia)
CROSS JOIN (VALUES (TIME '09:00', TIME '13:00'),
                   (TIME '16:00', TIME '20:00')) AS f(inicio, fin);

INSERT INTO horarios_trabajo (peluquero_id, dia_semana, hora_inicio, hora_fin)
SELECT p.id, d.dia, TIME '10:00', TIME '18:00'
FROM peluqueros p
JOIN usuarios u ON u.id = p.usuario_id AND u.email = 'lucia@peluqueria.com'
CROSS JOIN generate_series(1, 5) AS d(dia);

-- ---------------------------------------------------------------------
-- Turnos
--   "dia" = días desde el lunes de esta semana (7 = lunes próximo, -7 = lunes pasado).
--   La hora se interpreta en horario de Río Cuarto y se guarda como TIMESTAMPTZ.
--   El fin y el precio salen del servicio.
-- ---------------------------------------------------------------------
INSERT INTO turnos (cliente_id, peluquero_id, servicio_id, inicio, fin, precio, estado, notas)
SELECT c.id,
       p.id,
       s.id,
       t.inicio,
       t.inicio + make_interval(mins => s.duracion_minutos),
       s.precio,
       v.estado,
       v.notas
FROM (VALUES
    -- Semana que viene (pendientes)
    ('juan@mail.com',  'martin@peluqueria.com', 'Corte de cabello',  8, TIME '09:00', 'PENDIENTE',  NULL),
    ('sofia@mail.com', 'martin@peluqueria.com', 'Barba',             8, TIME '09:30', 'PENDIENTE',  'Es para mi pareja'),
    ('sofia@mail.com', 'lucia@peluqueria.com',  'Coloración',        7, TIME '10:00', 'PENDIENTE',  'Rubio ceniza'),
    ('juan@mail.com',  'lucia@peluqueria.com',  'Brushing',          9, TIME '14:00', 'PENDIENTE',  NULL),
    ('juan@mail.com',  'martin@peluqueria.com', 'Corte y barba',    10, TIME '17:00', 'PENDIENTE',  NULL),
    -- Cancelado: libera el horario, otro cliente puede reservar el mismo rango
    ('juan@mail.com',  'martin@peluqueria.com', 'Corte de cabello', 10, TIME '10:00', 'CANCELADO',  NULL),
    ('sofia@mail.com', 'martin@peluqueria.com', 'Corte de cabello', 10, TIME '10:00', 'PENDIENTE',  NULL),
    -- Semana pasada (historial)
    ('juan@mail.com',  'martin@peluqueria.com', 'Corte y barba',    -6, TIME '16:00', 'COMPLETADO', NULL),
    ('sofia@mail.com', 'lucia@peluqueria.com',  'Mechas',           -5, TIME '11:00', 'COMPLETADO', NULL),
    ('juan@mail.com',  'lucia@peluqueria.com',  'Brushing',         -4, TIME '15:00', 'CANCELADO',  'No pudo venir'),
    -- Pasó y nadie lo cerró: aparece en "Pendientes de cerrar" del panel de Martín
    ('sofia@mail.com', 'martin@peluqueria.com', 'Corte de cabello', -3, TIME '16:00', 'PENDIENTE',  NULL)
) AS v(cliente_email, peluquero_email, servicio, dia, hora, estado, notas)
CROSS JOIN LATERAL (
    SELECT ((date_trunc('week', current_date)::date + v.dia) + v.hora)
           AT TIME ZONE 'America/Argentina/Cordoba' AS inicio
) AS t
JOIN usuarios   c  ON c.email = v.cliente_email
JOIN usuarios   up ON up.email = v.peluquero_email
JOIN peluqueros p  ON p.usuario_id = up.id
JOIN servicios  s  ON s.nombre = v.servicio;

-- ---------------------------------------------------------------------
-- Auditoría coherente con los turnos cargados
-- ---------------------------------------------------------------------
-- Cada turno fue creado por su cliente unos días antes (y siempre en el pasado,
-- aunque el turno sea de la semana que viene).
INSERT INTO auditoria (usuario_id, accion, entidad, entidad_id, detalle, fecha)
SELECT t.cliente_id, 'CREAR', 'TURNO', t.id,
       jsonb_build_object('servicio_id', t.servicio_id, 'peluquero_id', t.peluquero_id,
                          -- mismo formato que guarda el backend: hora local, sin zona
                          'inicio', to_char(t.inicio AT TIME ZONE 'America/Argentina/Cordoba', 'YYYY-MM-DD"T"HH24:MI')),
       LEAST(t.inicio - INTERVAL '3 days', now() - t.id * INTERVAL '3 hours')
FROM turnos t;

-- Los completados los marcó el peluquero; los cancelados, el cliente.
INSERT INTO auditoria (usuario_id, accion, entidad, entidad_id, detalle, fecha)
SELECT CASE t.estado WHEN 'COMPLETADO' THEN p.usuario_id ELSE t.cliente_id END,
       CASE t.estado WHEN 'COMPLETADO' THEN 'COMPLETAR'  ELSE 'CANCELAR'   END,
       'TURNO', t.id,
       jsonb_build_object('estado_anterior', 'PENDIENTE', 'estado_nuevo', t.estado),
       LEAST(t.inicio + INTERVAL '1 hour', now())
FROM turnos t
JOIN peluqueros p ON p.id = t.peluquero_id
WHERE t.estado <> 'PENDIENTE';
