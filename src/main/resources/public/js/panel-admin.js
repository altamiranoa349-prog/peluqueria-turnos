// Panel del ADMIN: resumen, servicios, peluqueros, usuarios y auditoría (una pestaña cada uno).
import { api, query } from './api.js';
import {
  aFecha, badgeActivo, badgeRol, boton, cabeceraSeccion, cargarEn, confirmar, DIAS, debounce, el,
  estadoVacio, formato, formularioModal, hoyISO, iniciales, mostrarError, primerNombre, reemplazar,
  resumenHorarios, ROLES, sumarDias, tabla, tarjetasStats, toast,
} from './ui.js';
import { tarjetaTurno } from './componentes-turno.js';

const PESTANAS = [
  { id: 'resumen', texto: 'Resumen', render: renderResumen },
  { id: 'servicios', texto: 'Servicios', render: renderServicios },
  { id: 'peluqueros', texto: 'Peluqueros', render: renderPeluqueros },
  { id: 'usuarios', texto: 'Usuarios', render: renderUsuarios },
  { id: 'auditoria', texto: 'Auditoría', render: renderAuditoria },
];

let usuarioActual;

export function iniciar(main, usuario) {
  usuarioActual = usuario;
  const panel = el('section', { class: 'pestana-panel', role: 'tabpanel', id: 'panel-admin' });
  const botones = PESTANAS.map((p) => el('button', {
    type: 'button', role: 'tab', id: `tab-${p.id}`, 'aria-controls': 'panel-admin', 'aria-selected': 'false',
    onclick: () => mostrar(p.id),
  }, p.texto));

  reemplazar(main,
    el('div', { class: 'encabezado-pagina' },
      el('h1', {}, 'Administración'),
      el('p', { class: 'subtitulo' }, `Hola, ${primerNombre(usuario.nombre)}. Este es el estado de la peluquería.`)),
    el('div', { class: 'pestanas', role: 'tablist', 'aria-label': 'Secciones' }, botones),
    panel);

  function mostrar(id) {
    const pestana = PESTANAS.find((p) => p.id === id) ?? PESTANAS[0];
    botones.forEach((b, i) => b.setAttribute('aria-selected', String(PESTANAS[i] === pestana)));
    panel.setAttribute('aria-labelledby', `tab-${pestana.id}`);
    history.replaceState(null, '', `#${pestana.id}`); // al recargar se vuelve a la misma pestaña
    pestana.render(panel);
  }

  mostrar(location.hash.slice(1));
}

/* =====================================================================
   Resumen
   ===================================================================== */

async function renderResumen(panel) {
  const hoy = hoyISO();
  await cargarEn(panel, async () => {
    const [deHoy, proximos, completadosMes, actividad] = await Promise.all([
      api.get('/turnos' + query({ desde: hoy, hasta: hoy })),
      api.get('/turnos' + query({ estado: 'PENDIENTE', desde: hoy, hasta: sumarDias(hoy, 6) })),
      api.get('/turnos' + query({ estado: 'COMPLETADO', desde: `${hoy.slice(0, 8)}01`, hasta: hoy })),
      api.get('/auditoria?limite=8'),
    ]);
    const facturado = completadosMes.reduce((suma, t) => suma + Number(t.precio), 0);
    const siguientes = proximos.filter((t) => aFecha(t.inicio) > new Date()).slice(0, 5);

    return [
      el('div', { class: 'stats' }, tarjetasStats([
        ['Turnos hoy', deHoy.filter((t) => t.estado !== 'CANCELADO').length],
        ['Pendientes · 7 días', proximos.length],
        ['Completados del mes', completadosMes.length],
        ['Facturado del mes', formato.precio(facturado)],
      ])),
      el('div', { class: 'columnas' },
        el('section', { class: 'seccion' },
          cabeceraSeccion('Próximos turnos', el('a', { class: 'enlace', href: 'turnos.html' }, 'Ver agenda completa')),
          siguientes.length
            ? el('div', { class: 'lista-turnos' }, siguientes.map((t) => tarjetaTurno(t, usuarioActual, () => renderResumen(panel))))
            : estadoVacio('No hay turnos pendientes en los próximos 7 días.')),
        el('section', { class: 'seccion' },
          cabeceraSeccion('Actividad reciente',
            boton('Ver auditoría', 'enlace', () => document.getElementById('tab-auditoria').click())),
          listaActividad(actividad))),
    ];
  });
}

const VERBOS = { CREAR: 'creó', MODIFICAR: 'modificó', CANCELAR: 'canceló', COMPLETAR: 'completó', ELIMINAR: 'eliminó' };
const ENTIDADES = { TURNO: 'el turno', USUARIO: 'el usuario', SERVICIO: 'el servicio', PELUQUERO: 'el peluquero' };

function fraseActividad(registro) {
  const quien = registro.usuarioNombre ?? 'Sistema';
  if (registro.accion === 'REGISTRO') return `${quien} se registró como cliente`;
  const verbo = VERBOS[registro.accion] ?? registro.accion.toLowerCase();
  const que = ENTIDADES[registro.entidad] ?? registro.entidad.toLowerCase();
  return `${quien} ${verbo} ${que} #${registro.entidadId}`;
}

function listaActividad(registros) {
  if (!registros.length) return estadoVacio('Todavía no hay actividad.');
  return el('ul', { class: 'actividad' }, registros.map((r) =>
    el('li', {},
      el('span', { class: `punto punto--${r.accion.toLowerCase()}`, 'aria-hidden': 'true' }),
      el('div', {},
        el('p', {}, fraseActividad(r)),
        el('time', { datetime: r.fecha, title: formato.fechaHora(r.fecha) }, formato.haceCuanto(r.fecha))))));
}

/* =====================================================================
   Servicios
   ===================================================================== */

const CAMPOS_SERVICIO = [
  { nombre: 'nombre', etiqueta: 'Nombre', requerido: true, atributos: { maxlength: 100 } },
  { nombre: 'descripcion', etiqueta: 'Descripción', tipo: 'textarea', atributos: { maxlength: 500 } },
  { nombre: 'duracionMinutos', etiqueta: 'Duración (minutos)', tipo: 'number', requerido: true, ancho: 'medio', atributos: { min: 5, max: 480, step: 5 } },
  { nombre: 'precio', etiqueta: 'Precio ($)', tipo: 'number', requerido: true, ancho: 'medio', atributos: { min: 0, step: '0.01' } },
  { nombre: 'activo', etiqueta: 'Disponible para reservar', tipo: 'checkbox' },
];

function renderServicios(panel) {
  const contenedor = el('div');
  reemplazar(panel,
    el('div', { class: 'barra-herramientas' },
      el('h2', {}, 'Servicios'),
      boton('Nuevo servicio', 'boton', () => editar(null))),
    contenedor);

  const cargar = () => cargarEn(contenedor, async () => {
    const servicios = await api.get('/servicios?incluirInactivos=true');
    if (!servicios.length) return estadoVacio('Todavía no hay servicios cargados.');
    return tabla([
      { titulo: 'Servicio', celda: (s) => [el('strong', {}, s.nombre), s.descripcion && el('span', { class: 'celda-secundaria' }, s.descripcion)] },
      { titulo: 'Duración', celda: (s) => formato.duracion(s.duracionMinutos) },
      { titulo: 'Precio', celda: (s) => formato.precio(s.precio), clase: 'col-numero' },
      { titulo: 'Estado', celda: (s) => badgeActivo(s.activo) },
      {
        titulo: 'Acciones', clase: 'col-acciones', celda: (s) => el('div', { class: 'acciones-fila' },
          boton('Editar', 'boton boton--secundario boton--chico', () => editar(s)),
          boton('Eliminar', 'boton boton--fantasma boton--chico', () => eliminar(s))),
      },
    ], servicios);
  });

  async function editar(servicio) {
    const guardado = await formularioModal({
      titulo: servicio ? 'Editar servicio' : 'Nuevo servicio',
      campos: CAMPOS_SERVICIO,
      valores: servicio ?? { duracionMinutos: 30, activo: true },
      alEnviar: (datos) => (servicio ? api.put(`/servicios/${servicio.id}`, datos) : api.post('/servicios', datos)),
    });
    if (guardado) {
      toast(servicio ? 'Servicio actualizado.' : 'Servicio creado.');
      cargar();
    }
  }

  async function eliminar(servicio) {
    const confirmado = await confirmar({
      titulo: `¿Eliminar "${servicio.nombre}"?`,
      mensaje: 'Si el servicio ya tiene turnos no se puede eliminar: en ese caso desactivalo para que no se pueda reservar.',
      textoAceptar: 'Eliminar',
      peligro: true,
    });
    if (!confirmado) return;
    try {
      await api.del(`/servicios/${servicio.id}`);
      toast('Servicio eliminado.');
      cargar();
    } catch (error) {
      mostrarError(error);
    }
  }

  cargar();
}

/* =====================================================================
   Peluqueros
   ===================================================================== */

function camposPeluquero(esNuevo) {
  return [
    { nombre: 'nombre', etiqueta: 'Nombre y apellido', requerido: true, atributos: { maxlength: 100 } },
    { nombre: 'email', etiqueta: 'Email', tipo: 'email', requerido: true, ancho: 'medio', atributos: { maxlength: 150 } },
    { nombre: 'telefono', etiqueta: 'Teléfono', tipo: 'tel', ancho: 'medio', atributos: { maxlength: 30 } },
    {
      nombre: 'password',
      etiqueta: esNuevo ? 'Contraseña inicial' : 'Nueva contraseña',
      tipo: 'password',
      requerido: esNuevo,
      ayuda: esNuevo ? 'Mínimo 8 caracteres, con letras y números.' : 'Dejala vacía para no cambiarla.',
      atributos: { minlength: 8, maxlength: 72, autocomplete: 'new-password' },
    },
    { nombre: 'especialidad', etiqueta: 'Especialidad', atributos: { maxlength: 150 } },
    {
      nombre: 'horarios', etiqueta: 'Horarios de atención', tipo: 'custom', crear: editorHorarios,
      ayuda: 'Podés cargar varias franjas el mismo día (por ejemplo, horario cortado).',
    },
    { nombre: 'activo', etiqueta: 'Atiende turnos (activo)', tipo: 'checkbox' },
  ];
}

/** Editor de franjas horarias: filas de [día][desde][hasta][quitar]. */
function editorHorarios(horarios) {
  const lista = el('div', { class: 'horarios-lista' });
  const filas = [];

  function agregarFila(h = { diaSemana: 1, horaInicio: '09:00', horaFin: '18:00' }) {
    const dia = el('select', { 'aria-label': 'Día' }, DIAS.slice(1).map((nombre, i) => el('option', { value: i + 1 }, nombre)));
    dia.value = String(h.diaSemana);
    const desde = el('input', { type: 'time', value: h.horaInicio.slice(0, 5), required: true, 'aria-label': 'Desde' });
    const hasta = el('input', { type: 'time', value: h.horaFin.slice(0, 5), required: true, 'aria-label': 'Hasta' });
    const fila = { leer: () => ({ diaSemana: Number(dia.value), horaInicio: desde.value, horaFin: hasta.value }) };
    fila.nodo = el('div', { class: 'horario-fila' }, dia, desde, el('span', {}, 'a'), hasta,
      boton('×', 'boton boton--fantasma boton-icono', () => {
        fila.nodo.remove();
        filas.splice(filas.indexOf(fila), 1);
      }, { 'aria-label': 'Quitar franja', title: 'Quitar franja' }));
    filas.push(fila);
    lista.append(fila.nodo);
  }

  (horarios ?? [undefined]).forEach((h) => agregarFila(h));
  return {
    nodo: el('div', { class: 'editor-horarios' }, lista,
      boton('+ Agregar franja', 'boton boton--secundario boton--chico', () => agregarFila())),
    leer: () => filas.map((f) => f.leer()),
  };
}

function renderPeluqueros(panel) {
  const contenedor = el('div');
  reemplazar(panel,
    el('div', { class: 'barra-herramientas' },
      el('h2', {}, 'Peluqueros'),
      boton('Nuevo peluquero', 'boton', () => editar(null))),
    contenedor);

  const cargar = () => cargarEn(contenedor, async () => {
    const peluqueros = await api.get('/peluqueros');
    if (!peluqueros.length) return estadoVacio('Todavía no hay peluqueros cargados.');
    return el('div', { class: 'grilla' }, peluqueros.map((p) =>
      el('article', { class: 'tarjeta tarjeta-peluquero' },
        el('div', { class: 'tarjeta-cabecera' },
          el('span', { class: 'avatar avatar--grande', 'aria-hidden': 'true' }, iniciales(p.nombre)),
          el('div', {}, el('h3', {}, p.nombre), el('p', { class: 'texto-suave' }, p.especialidad ?? 'Sin especialidad')),
          badgeActivo(p.activo)),
        el('ul', { class: 'datos' }, el('li', {}, p.email), p.telefono && el('li', {}, p.telefono)),
        el('div', { class: 'horario-semanal' }, resumenHorarios(p.horarios).map((t) => el('span', { class: 'chip' }, t))),
        el('div', { class: 'tarjeta-acciones' },
          boton('Eliminar', 'boton boton--fantasma boton--chico', () => eliminar(p)),
          boton('Editar', 'boton boton--secundario boton--chico', () => editar(p))))));
  });

  async function editar(peluquero) {
    const guardado = await formularioModal({
      titulo: peluquero ? `Editar a ${peluquero.nombre}` : 'Nuevo peluquero',
      campos: camposPeluquero(!peluquero),
      valores: peluquero ?? { activo: true },
      alEnviar: (datos) => (peluquero ? api.put(`/peluqueros/${peluquero.id}`, datos) : api.post('/peluqueros', datos)),
    });
    if (guardado) {
      toast(peluquero ? 'Peluquero actualizado.' : 'Peluquero creado. Ya puede ingresar con su email.');
      cargar();
    }
  }

  async function eliminar(peluquero) {
    const confirmado = await confirmar({
      titulo: `¿Eliminar a ${peluquero.nombre}?`,
      mensaje: 'Se borra su usuario y sus horarios. Si ya tiene turnos, desactivalo en lugar de eliminarlo para conservar el historial.',
      textoAceptar: 'Eliminar',
      peligro: true,
    });
    if (!confirmado) return;
    try {
      await api.del(`/peluqueros/${peluquero.id}`);
      toast('Peluquero eliminado.');
      cargar();
    } catch (error) {
      mostrarError(error);
    }
  }

  cargar();
}

/* =====================================================================
   Usuarios
   ===================================================================== */

function camposUsuario(usuario) {
  const esPeluquero = usuario?.rol === 'PELUQUERO';
  return [
    { nombre: 'nombre', etiqueta: 'Nombre y apellido', requerido: true, atributos: { maxlength: 100 } },
    { nombre: 'email', etiqueta: 'Email', tipo: 'email', requerido: true, ancho: 'medio', atributos: { maxlength: 150 } },
    { nombre: 'telefono', etiqueta: 'Teléfono', tipo: 'tel', ancho: 'medio', atributos: { maxlength: 30 } },
    {
      nombre: 'rol',
      etiqueta: 'Rol',
      tipo: 'select',
      // El rol PELUQUERO se asigna desde la pestaña Peluqueros (así siempre tiene perfil y horarios).
      opciones: esPeluquero ? [{ valor: 'PELUQUERO', etiqueta: ROLES.PELUQUERO }]
        : [{ valor: 'CLIENTE', etiqueta: ROLES.CLIENTE }, { valor: 'ADMIN', etiqueta: ROLES.ADMIN }],
      deshabilitado: esPeluquero,
      ayuda: esPeluquero ? 'Los peluqueros se dan de alta y de baja desde la pestaña Peluqueros.' : null,
    },
    {
      nombre: 'password',
      etiqueta: usuario ? 'Nueva contraseña' : 'Contraseña',
      tipo: 'password',
      requerido: !usuario,
      ayuda: usuario ? 'Dejala vacía para no cambiarla.' : 'Mínimo 8 caracteres, con letras y números.',
      atributos: { minlength: 8, maxlength: 72, autocomplete: 'new-password' },
    },
    { nombre: 'activo', etiqueta: 'Cuenta activa (puede iniciar sesión)', tipo: 'checkbox' },
  ];
}

function renderUsuarios(panel) {
  const busqueda = el('input', { type: 'search', placeholder: 'Buscar por nombre o email', 'aria-label': 'Buscar usuarios' });
  const filtroRol = el('select', { 'aria-label': 'Filtrar por rol' },
    el('option', { value: '' }, 'Todos los roles'),
    Object.entries(ROLES).map(([valor, texto]) => el('option', { value: valor }, texto)));
  const contenedor = el('div');

  reemplazar(panel,
    el('div', { class: 'barra-herramientas' },
      el('h2', {}, 'Usuarios'),
      boton('Nuevo usuario', 'boton', () => editar(null))),
    el('div', { class: 'filtros filtros--compactos' }, busqueda, filtroRol),
    contenedor);

  const cargar = () => cargarEn(contenedor, async () => {
    const usuarios = await api.get('/usuarios' + query({ q: busqueda.value.trim(), rol: filtroRol.value }));
    if (!usuarios.length) return estadoVacio('No se encontraron usuarios.');
    return tabla([
      {
        titulo: 'Nombre', celda: (u) => [el('strong', {}, u.nombre),
          u.id === usuarioActual.usuarioId && el('span', { class: 'celda-secundaria' }, 'Tu cuenta')],
      },
      { titulo: 'Email', celda: (u) => u.email },
      { titulo: 'Teléfono', celda: (u) => u.telefono ?? '—' },
      { titulo: 'Rol', celda: (u) => badgeRol(u.rol) },
      { titulo: 'Estado', celda: (u) => badgeActivo(u.activo) },
      { titulo: 'Acciones', clase: 'col-acciones', celda: (u) => boton('Editar', 'boton boton--secundario boton--chico', () => editar(u)) },
    ], usuarios);
  });

  async function editar(usuario) {
    const guardado = await formularioModal({
      titulo: usuario ? `Editar a ${usuario.nombre}` : 'Nuevo usuario',
      campos: camposUsuario(usuario),
      valores: usuario ?? { rol: 'CLIENTE', activo: true },
      alEnviar: (datos) => (usuario ? api.put(`/usuarios/${usuario.id}`, datos) : api.post('/usuarios', datos)),
    });
    if (guardado) {
      toast(usuario ? 'Usuario actualizado.' : 'Usuario creado.');
      cargar();
    }
  }

  busqueda.addEventListener('input', debounce(cargar, 300));
  filtroRol.addEventListener('change', cargar);
  cargar();
}

/* =====================================================================
   Auditoría
   ===================================================================== */

const ENTIDADES_AUDITORIA = ['TURNO', 'USUARIO', 'SERVICIO', 'PELUQUERO'];
const ACCIONES_AUDITORIA = ['CREAR', 'MODIFICAR', 'CANCELAR', 'COMPLETAR', 'ELIMINAR', 'REGISTRO'];

function renderAuditoria(panel) {
  const opciones = (todas, valores) => [el('option', { value: '' }, todas), valores.map((v) => el('option', { value: v }, v))];
  const filtros = {
    entidad: el('select', {}, opciones('Todas', ENTIDADES_AUDITORIA)),
    accion: el('select', {}, opciones('Todas', ACCIONES_AUDITORIA)),
    desde: el('input', { type: 'date' }),
    hasta: el('input', { type: 'date' }),
  };
  const etiquetado = (texto, control) => el('label', { class: 'campo' }, el('span', { class: 'campo-etiqueta' }, texto), control);
  const contenedor = el('div');

  reemplazar(panel,
    el('div', { class: 'barra-herramientas' },
      el('div', {}, el('h2', {}, 'Auditoría'),
        el('p', { class: 'texto-suave' }, 'Quién hizo qué y cuándo. Se muestran los últimos 200 movimientos.'))),
    el('div', { class: 'filtros' },
      etiquetado('Entidad', filtros.entidad), etiquetado('Acción', filtros.accion),
      etiquetado('Desde', filtros.desde), etiquetado('Hasta', filtros.hasta)),
    contenedor);

  const cargar = () => cargarEn(contenedor, async () => {
    const registros = await api.get('/auditoria' + query(Object.fromEntries(
      Object.entries(filtros).map(([clave, control]) => [clave, control.value]))));
    if (!registros.length) return estadoVacio('No hay movimientos con esos filtros.');
    return tabla([
      { titulo: 'Fecha', celda: (a) => el('time', { datetime: a.fecha }, formato.fechaHora(a.fecha)), clase: 'col-fecha' },
      { titulo: 'Usuario', celda: (a) => a.usuarioNombre ?? 'Sistema' },
      { titulo: 'Acción', celda: (a) => el('span', { class: `badge badge--accion-${a.accion.toLowerCase()}` }, a.accion) },
      { titulo: 'Entidad', celda: (a) => `${a.entidad} #${a.entidadId ?? '—'}` },
      { titulo: 'Detalle', celda: (a) => resumenDetalle(a.detalle), clase: 'col-detalle' },
    ], registros);
  });

  Object.values(filtros).forEach((control) => control.addEventListener('change', cargar));
  cargar();
}

/** Convierte el JSON de detalle en texto legible. Para modificaciones muestra solo lo que cambió. */
function resumenDetalle(detalle) {
  if (!detalle || typeof detalle !== 'object') return '—';
  if (detalle.antes && detalle.despues) {
    const cambios = Object.keys(detalle.despues)
      .filter((clave) => JSON.stringify(detalle.antes[clave]) !== JSON.stringify(detalle.despues[clave]))
      .map((clave) => (clave === 'horarios'
        ? 'horarios actualizados'
        : `${clave}: ${valorCorto(detalle.antes[clave])} → ${valorCorto(detalle.despues[clave])}`));
    if (detalle.cambioPassword) cambios.push('contraseña cambiada');
    return cambios.length ? cambios.join(' · ') : 'Sin cambios en los datos';
  }
  return Object.entries(detalle).map(([clave, valor]) => `${clave}: ${valorCorto(valor)}`).join(' · ');
}

function valorCorto(valor) {
  if (valor === null || valor === undefined) return '—';
  if (typeof valor === 'object') return valor.nombre ?? JSON.stringify(valor).slice(0, 60);
  if (typeof valor === 'string' && /^\d{4}-\d{2}-\d{2}T/.test(valor)) return formato.fechaHora(valor);
  return String(valor);
}
