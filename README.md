# Peluquería Río Cuarto · Gestión de turnos

Aplicación web full-stack para que una peluquería de Río Cuarto (Córdoba, Argentina) gestione sus turnos.
Los clientes reservan desde el celular eligiendo servicio, peluquero y horario libre; cada peluquero maneja
su agenda; y la administración gestiona servicios, equipo, usuarios y ve una auditoría completa de lo que pasa en el sistema.

Proyecto de portfolio: backend en **Java 17 + Spark**, **PostgreSQL** con JDBC puro, frontend en **HTML, CSS y JavaScript sin frameworks**,
todo levantado con **Docker Compose** en un solo comando.

---

## Contenido

- [Capturas](#capturas)
- [Funcionalidades](#funcionalidades)
- [Tecnologías](#tecnologías)
- [Cómo correrlo](#cómo-correrlo)
- [Usuarios de prueba](#usuarios-de-prueba)
- [API REST](#api-rest)
- [Modelo de datos](#modelo-de-datos)
- [Arquitectura](#arquitectura)
- [Decisiones técnicas](#decisiones-técnicas)
- [Seguridad](#seguridad)
- [Tests](#tests)
- [Limitaciones y próximos pasos](#limitaciones-y-próximos-pasos)

---

## Capturas

<!-- Guardar las imágenes en docs/capturas/ con estos nombres y se van a ver automáticamente. -->

| Ingreso | Reserva en 4 pasos |
|---|---|
| ![Pantalla de ingreso](docs/capturas/login.png) | ![Reserva de turno](docs/capturas/reserva.png) |

| Panel del cliente | Agenda del peluquero |
|---|---|
| ![Panel del cliente](docs/capturas/panel-cliente.png) | ![Agenda del peluquero](docs/capturas/agenda-peluquero.png) |

| Administración: resumen | Administración: auditoría |
|---|---|
| ![Resumen del administrador](docs/capturas/admin-resumen.png) | ![Auditoría](docs/capturas/admin-auditoria.png) |

| Versión celular |
|---|
| ![Vista en celular](docs/capturas/celular.png) |

---

## Funcionalidades

**Cliente**
- Se registra solo y entra con email y contraseña.
- Reserva en 4 pasos: servicio → peluquero → día y horario libre → confirmación.
- Ve sus próximos turnos y su historial; cancela turnos que todavía no empezaron.

**Peluquero**
- Agenda día por día con totales (turnos, pendientes, completados, facturación del día).
- Sección "Pendientes de cerrar": turnos que ya pasaron y hay que marcar como completados o cancelados.
- Ve sus horarios de atención.

**Administración**
- Resumen: turnos de hoy, pendientes de la semana, completados y facturado del mes, actividad reciente.
- CRUD de servicios (nombre, descripción, duración, precio, activo).
- CRUD de peluqueros con sus horarios semanales, incluido horario cortado (por ejemplo, 9 a 13 y 16 a 20).
- Gestión de usuarios: alta, edición, cambio de rol, desactivación y reseteo de contraseña.
- Reserva turnos en nombre de un cliente (por ejemplo, cuando llama por teléfono).
- Auditoría: quién hizo qué y cuándo, con filtros y detalle de lo que cambió ("precio: 8000 → 9000").

**Reglas de negocio**
- No se permiten turnos superpuestos para el mismo peluquero, ni en el pasado, ni fuera de su horario.
- Los horarios disponibles se calculan según la duración del servicio y la agenda del peluquero.
- Un turno cancelado libera su horario al instante.
- Filtros y búsqueda de turnos por fecha, peluquero, estado y nombre de cliente o servicio.

---

## Tecnologías

| Capa | Tecnología | Para qué |
|---|---|---|
| Backend | Java 17, [Spark Java](https://sparkjava.com/) 2.9 | API REST liviana sobre Jetty embebido |
| Base de datos | PostgreSQL 16, JDBC puro, HikariCP | Persistencia, restricciones e índices; pool de conexiones |
| Seguridad | jBCrypt, sesiones propias con cookie `HttpOnly` | Hash de contraseñas y autenticación |
| JSON | Gson | Serialización (con soporte de `record`) |
| Frontend | HTML, CSS y JavaScript (módulos ES) | Interfaz sin frameworks ni build |
| Build | Maven (+ maven-shade para un JAR ejecutable) | Compilación, dependencias y tests |
| Tests | JUnit 5 | Tests unitarios de reglas de negocio y permisos |
| Infraestructura | Docker, Docker Compose | Levantar app + base con un comando |

---

## Cómo correrlo

### Con Docker (recomendado)

Requisitos: [Docker Desktop](https://www.docker.com/products/docker-desktop/).

```bash
git clone https://github.com/altamiranoa349-prog/peluqueria-turnos.git
cd peluqueria-turnos
cp .env.example .env        # en Windows (PowerShell): Copy-Item .env.example .env
# Editá .env y poné una contraseña en POSTGRES_PASSWORD
docker compose up --build
```

Abrí **http://localhost:8080** y entrá con alguno de los [usuarios de prueba](#usuarios-de-prueba).

- La primera vez la base se crea y se carga con datos de prueba (`db/01-schema.sql` y `db/02-datos-prueba.sql`).
- Los datos se guardan en un volumen y sobreviven a `docker compose down`.
- Para volver a los datos de prueba originales: `docker compose down -v` y de nuevo `docker compose up`.
- La base queda accesible solo desde tu computadora en `localhost:5432` (útil para DBeaver o pgAdmin).

### Variables de entorno

Toda la configuración se lee del entorno; no hay credenciales en el código. Ver [`.env.example`](.env.example).

| Variable | Obligatoria | Por defecto | Descripción |
|---|---|---|---|
| `POSTGRES_PASSWORD` | Sí | — | Contraseña de la base (compose no arranca sin ella) |
| `POSTGRES_DB` / `POSTGRES_USER` | No | `peluqueria` | Nombre de la base y usuario |
| `APP_PORT` | No | `8080` | Puerto de la app en tu computadora |
| `DB_HOST_PORT` | No | `5432` | Puerto de la base en tu computadora |
| `COOKIE_SECURE` | No | `false` | `true` cuando se sirve por HTTPS |
| `SESSION_TIMEOUT_MINUTES` | No | `480` | Minutos de inactividad hasta que vence la sesión |

La aplicación Java, por su parte, lee `DB_URL`, `DB_USER`, `DB_PASSWORD`, `PORT` y, opcionalmente, `STATIC_DIR`
(ver [desarrollo](#sin-docker--modo-desarrollo)). Compose se las pasa armadas a partir de las de arriba.

### Sin Docker / modo desarrollo

Requisitos: Java 17, Maven 3.9 y un PostgreSQL con los scripts de `db/` ejecutados.

```bash
mvn package
DB_URL=jdbc:postgresql://localhost:5432/peluqueria DB_USER=peluqueria DB_PASSWORD=... \
  java -jar target/peluqueria-turnos.jar
```

Con `STATIC_DIR=src/main/resources/public` el frontend se sirve desde esa carpeta y los cambios de HTML, CSS o JS
se ven recargando el navegador, sin recompilar.

---

## Usuarios de prueba

La pantalla de ingreso tiene botones para entrar directo con cada perfil.

| Rol | Email | Contraseña |
|---|---|---|
| Administración | `admin@peluqueria.com` | `Admin123!` |
| Peluquero | `martin@peluqueria.com` | `Peluquero123!` |
| Peluquera | `lucia@peluqueria.com` | `Peluquero123!` |
| Cliente | `juan@mail.com` | `Cliente123!` |
| Cliente | `sofia@mail.com` | `Cliente123!` |

Los turnos de prueba se generan relativos a la fecha en que se crea la base: siempre hay turnos la semana que viene,
historial de la semana pasada y un turno pasado sin cerrar en la agenda de Martín.

---

## API REST

Todas las rutas están bajo `/api`, reciben y devuelven JSON y requieren sesión, salvo las marcadas como públicas.
Las fechas viajan en ISO 8601 y en hora local de Río Cuarto: `2026-12-08`, `09:30`, `2026-12-08T09:30`.

### Autenticación

| Método | Ruta | Acceso | Respuestas |
|---|---|---|---|
| `POST` | `/api/auth/registro` | Pública | `201` crea un CLIENTE e inicia sesión · `400` · `409` email repetido |
| `POST` | `/api/auth/login` | Pública | `200` · `400` · `401` credenciales inválidas · `403` cuenta desactivada |
| `POST` | `/api/auth/logout` | Pública | `200` |
| `GET` | `/api/auth/yo` | Con sesión | `200` usuario logueado · `401` |
| `GET` | `/api/salud` | Pública | `200` si la app y la base responden (lo usa el healthcheck de Docker) |

### Turnos y disponibilidad

| Método | Ruta | Acceso | Notas |
|---|---|---|---|
| `GET` | `/api/turnos` | Todos | Filtros: `desde`, `hasta`, `peluqueroId`, `clienteId`, `estado`, `q`. **El cliente solo recibe los suyos y el peluquero solo su agenda**, aunque pida otra cosa. |
| `GET` | `/api/turnos/{id}` | Todos | `403` si el turno no es propio |
| `POST` | `/api/turnos` | Cliente, Admin | `201` · `400` pasado o fuera de horario · `409` superpuesto. El admin indica `clienteId`. |
| `PATCH` | `/api/turnos/{id}/cancelar` | Dueño, su peluquero, Admin | El cliente solo cancela turnos que no empezaron. `409` si ya no está pendiente. |
| `PATCH` | `/api/turnos/{id}/completar` | Su peluquero, Admin | Solo turnos que ya empezaron |
| `GET` | `/api/disponibilidad` | Todos | `peluqueroId`, `servicioId`, `fecha` → horarios libres cada 15 minutos |

### Servicios, peluqueros y usuarios

| Método | Ruta | Acceso | Notas |
|---|---|---|---|
| `GET` | `/api/servicios` | Todos | Solo activos; el admin puede pedir `?incluirInactivos=true` |
| `GET` | `/api/servicios/{id}` | Todos | |
| `POST` · `PUT` | `/api/servicios` · `/api/servicios/{id}` | Admin | `409` nombre repetido |
| `DELETE` | `/api/servicios/{id}` | Admin | `409` si tiene turnos (se sugiere desactivarlo) |
| `GET` | `/api/peluqueros` · `/api/peluqueros/{id}` | Todos | Incluye los horarios. El cliente ve solo los activos. |
| `POST` · `PUT` | `/api/peluqueros` · `/api/peluqueros/{id}` | Admin | Crea o edita usuario, perfil y horarios en una sola transacción |
| `DELETE` | `/api/peluqueros/{id}` | Admin | `409` si tiene turnos |
| `GET` | `/api/usuarios` · `/api/usuarios/{id}` | Admin | Filtros: `rol`, `q` |
| `POST` · `PUT` | `/api/usuarios` · `/api/usuarios/{id}` | Admin | Desactivar o cambiar rol/contraseña cierra las sesiones de ese usuario |
| `GET` | `/api/auditoria` | Admin | Filtros: `entidad`, `accion`, `usuarioId`, `desde`, `hasta`, `limite` |

### Ejemplo: reservar un turno

```http
POST /api/turnos
Content-Type: application/json

{ "peluqueroId": 1, "servicioId": 1, "inicio": "2026-12-08T10:00", "notas": "Corte bien corto" }
```

```json
201 Created
Location: /api/turnos/12

{
  "id": 12,
  "clienteId": 4, "clienteNombre": "Juan Pérez",
  "peluqueroId": 1, "peluqueroNombre": "Martín Sosa",
  "servicioId": 1, "servicioNombre": "Corte de cabello",
  "inicio": "2026-12-08T10:00", "fin": "2026-12-08T10:30",
  "precio": 8000.00, "estado": "PENDIENTE", "notas": "Corte bien corto"
}
```

### Formato de error

Todos los errores tienen la misma forma, con un mensaje pensado para mostrarle al usuario:

```json
409 Conflict
{ "status": 409, "mensaje": "El peluquero ya tiene un turno en ese horario.", "detalles": [] }
```

```json
400 Bad Request
{
  "status": 400,
  "mensaje": "Hay datos inválidos.",
  "detalles": [
    "El campo 'nombre' es obligatorio.",
    "La contraseña debe tener entre 8 y 72 caracteres e incluir letras y números."
  ]
}
```

---

## Modelo de datos

Seis tablas normalizadas con claves foráneas, `CHECK`, índices y dos restricciones `EXCLUDE`.
El diagrama completo, con las restricciones y el porqué de cada decisión, está en [`docs/diagrama-er.md`](docs/diagrama-er.md).

```mermaid
erDiagram
    USUARIOS ||--o| PELUQUEROS : "es (rol PELUQUERO)"
    USUARIOS ||--o{ TURNOS : "reserva"
    PELUQUEROS ||--o{ TURNOS : "atiende"
    SERVICIOS ||--o{ TURNOS : "se presta en"
    PELUQUEROS ||--o{ HORARIOS_TRABAJO : "trabaja en"
    USUARIOS |o--o{ AUDITORIA : "realiza"
```

---

## Arquitectura

```
Navegador (HTML + CSS + JS)
        │  fetch, JSON, cookie de sesión
        ▼
┌─ Spark (Jetty) ───────────────────────────────────────────────┐
│  AuthFilter ── exige sesión en /api/* (401)                   │
│  controller ── lee el request, llama al servicio, responde    │
│  service ───── reglas de negocio y permisos por rol (403)     │
│  repository ── SQL con PreparedStatement                      │
│  ManejadorErrores ── toda excepción → JSON con su código HTTP │
└───────────────────────────────────────────────────────────────┘
        │  JDBC (HikariCP)
        ▼
PostgreSQL (restricciones, índices, EXCLUDE)
```

```
peluqueria-turnos/
├── db/                       Esquema SQL y datos de prueba
├── docs/                     Diagrama ER y capturas
├── src/main/java/ar/com/peluqueria/
│   ├── App.java              Arma las dependencias (sin framework de DI) y registra las rutas
│   ├── config/               Variables de entorno y pool de conexiones
│   ├── controller/           Rutas HTTP (finitas, sin lógica)
│   ├── service/              Reglas de negocio, ValidadorTurnos, DisponibilidadService
│   ├── repository/           JDBC: Jdbc (helper), Consulta (filtros seguros), un repositorio por tabla
│   ├── security/             Sesiones, cookie, BCrypt, AuthFilter, Permisos
│   ├── model/ · dto/         Records de dominio y de entrada/salida
│   ├── exception/            Excepciones con código HTTP y manejador central
│   └── util/                 JSON, fechas, validador
├── src/main/resources/public/  Frontend (index, panel, turnos; js/ y css/)
├── src/test/java/            Tests JUnit 5
├── Dockerfile · docker-compose.yml · .env.example
└── pom.xml
```

---

## Decisiones técnicas

**Sesiones en el servidor en lugar de JWT.**
El navegador recibe solo un token aleatorio de 256 bits en una cookie `HttpOnly; SameSite=Strict`. Como frontend y API
están en el mismo dominio, no hace falta un token sin estado. Así JavaScript no puede leer la sesión (un XSS no la roba),
el navegador no la manda desde otros sitios (CSRF), y cerrar sesión o desactivar a un usuario corta su acceso al instante;
con JWT el token sigue sirviendo hasta que vence. La contra: las sesiones viven en memoria y se pierden al reiniciar.
Para varias instancias se moverían a Redis o a una tabla.

**JDBC puro con un helper chico, sin ORM.**
Las consultas quedan a la vista y se pueden explicar línea por línea. La clase `Jdbc` centraliza lo repetitivo:
siempre `PreparedStatement`, abrir y cerrar conexiones, transacciones y traducir errores de PostgreSQL
(por ejemplo, `23P01` → `409 "El peluquero ya tiene un turno en ese horario."`). `Consulta` arma los filtros opcionales
concatenando solo fragmentos fijos; los valores del usuario siempre van como parámetros.

**Turnos superpuestos: validación en Java y red de seguridad en la base.**
`ValidadorTurnos` da el mensaje claro y es fácil de testear. Pero si dos personas reservan el mismo horario en el mismo
milisegundo, las dos pasan la validación; por eso la tabla tiene una restricción
`EXCLUDE USING gist (peluquero_id WITH =, tstzrange(inicio, fin) WITH &&) WHERE (estado <> 'CANCELADO')`,
que rechaza la segunda. Los cambios de estado usan concurrencia optimista (`UPDATE ... WHERE estado = 'PENDIENTE'`).

**Lógica de negocio como funciones puras.**
`ValidadorTurnos`, `DisponibilidadService.calcular` y `Permisos` reciben todo por parámetro (incluso "ahora").
No tocan la base ni el reloj, así que se testean sin mocks y siempre dan el mismo resultado.

**Transacciones explícitas.**
`jdbc.enTransaccion(...)` guarda la conexión por hilo (Spark atiende cada request en uno), así varios repositorios
comparten la misma transacción sin pasarse la conexión. La auditoría se escribe en la misma transacción que la operación:
si la operación falla, no queda un registro falso.

**Fechas.**
La peluquería está en un solo lugar: la API trabaja con hora local (`LocalDateTime`) y la base guarda `TIMESTAMPTZ`.
La conversión con `America/Argentina/Cordoba` está en un único lugar (`Fechas`).

**Datos que se conservan.**
El precio se copia al turno al reservar (si el servicio aumenta, el historial no cambia). Servicios, peluqueros y clientes
con turnos no se pueden borrar (`ON DELETE RESTRICT` → 409): se desactivan. El rol PELUQUERO se asigna solo desde
la sección Peluqueros, así todo peluquero tiene siempre su perfil y sus horarios.

**Frontend sin frameworks ni build.**
Módulos ES nativos, `fetch` y `<dialog>`. Cada rol carga solo su módulo (`import()` dinámico). El diseño es mobile-first:
en pantallas chicas las tablas se convierten en tarjetas y los modales suben desde abajo.

**Spark Java.**
Es liviano y fácil de leer (las rutas se ven todas en `App.java` y los controladores), pero casi no recibe
mantenimiento desde 2022. Para un proyecto nuevo en producción elegiría [Javalin](https://javalin.io/), su sucesor
natural con una API muy parecida.

---

## Seguridad

- **Contraseñas:** BCrypt con costo 12 y sal aleatoria. Largo máximo de 72 caracteres (el límite real de BCrypt).
- **Login:** mismo mensaje para "email inexistente" y "contraseña incorrecta", y mismo tiempo de respuesta en los dos casos
  (se verifica contra un hash ficticio), para no revelar qué emails están registrados. Al iniciar sesión se descarta
  el token anterior (evita la fijación de sesión).
- **Autorización en el backend:** cada servicio verifica el rol; el frontend solo oculta botones. El alcance de los listados
  se fuerza en el servidor (un cliente nunca recibe turnos ajenos).
- **Inyección SQL:** todas las consultas con parámetros; los comodines de búsqueda (`%`, `_`) se escapan.
- **XSS:** el frontend nunca usa `innerHTML` con datos (todo se agrega como texto) y una *Content-Security-Policy*
  impide ejecutar scripts inline o de otros dominios.
- **Encabezados:** `X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy` y `Cache-Control: no-store` en la API.
- **Errores:** los errores inesperados se registran completos en el log, pero al cliente solo le llega un mensaje genérico.
- **Infraestructura:** credenciales solo en variables de entorno, la app corre con un usuario sin privilegios
  dentro del contenedor y la base se publica solo en `127.0.0.1`.

---

## Tests

```bash
mvn test
# o, sin Maven instalado:
docker run --rm -v "$PWD:/app" -v peluqueria-m2:/root/.m2 -w /app maven:3.9-eclipse-temurin-17 mvn test
```

**46 tests unitarios con JUnit 5** sobre la lógica más importante:

| Clase | Tests | Qué cubre |
|---|---|---|
| `ValidadorTurnosTest` | 18 | Superposición (5 formas de pisar un turno, y turnos pegados permitidos), turnos en el pasado, fuera de horario, día no laborable, cruce de medianoche |
| `PermisosTest` | 11 | Ver, cancelar, completar y reservar según el rol; alcance forzado de los listados |
| `DisponibilidadServiceTest` | 7 | Horarios libres, ocupados, horas ya pasadas, coherencia con el validador |
| `SesionStoreTest` | 7 | Vencimiento por inactividad (con un reloj controlable), logout, cierre de sesiones de un usuario |
| `PasswordHasherTest` | 3 | Hash, verificación, sal aleatoria |

`docker compose up --build` también corre los tests: si alguno falla, la imagen no se construye.

---

## Limitaciones y próximos pasos

- **Tests de integración** de repositorios y endpoints con [Testcontainers](https://testcontainers.com/) (PostgreSQL real en los tests).
- **Migraciones con Flyway:** hoy los scripts de `db/` corren solo al crear la base; para evolucionar el esquema en producción hace falta versionarlo.
- **Sesiones compartidas** (Redis o tabla) para poder correr más de una instancia.
- **Límite de intentos de login** para frenar ataques de fuerza bruta.
- **Recuperación de contraseña** por email y **recordatorios de turno** por email o WhatsApp.
- **Paginación** en los listados (hoy tienen un tope de 500 turnos y 1000 registros de auditoría).
- **Integración continua** con GitHub Actions que corra los tests en cada push.

---

Hecho por **[Tu nombre]** · Analista en Computación · [LinkedIn](https://www.linkedin.com/in/tu-usuario) · [GitHub](https://github.com/altamiranoa349-prog)
