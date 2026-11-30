// Pantalla de turnos: reserva en 4 pasos (cliente y admin) + listado con filtros (todos los roles).
import { api, query, requerirSesion } from './api.js';
import {
  aFecha, bloqueError, cargando, debounce, diaSemanaISO, el, estadoVacio, formato, hoyISO,
  mostrarError, reemplazar, renderEncabezado, resumenHorarios, sumarDias, toast,
} from './ui.js';
import { tarjetaTurno } from './componentes-turno.js';

const DIAS_A_OFRECER = 14;
const $ = (id) => document.getElementById(id);

const usuario = await requerirSesion();
renderEncabezado(usuario, 'turnos');

if (usuario.rol === 'PELUQUERO') {
  $('subtitulo-pagina').textContent = 'Buscá y gestioná los turnos de tu agenda.';
} else if (usuario.rol === 'ADMIN') {
  $('subtitulo-pagina').textContent = 'Reservá turnos para tus clientes y gestioná la agenda de todo el equipo.';
} else {
  $('titulo-pagina').textContent = 'Mis turnos';
}

/* =====================================================================
   Reserva
   ===================================================================== */

const reserva = { servicio: null, peluquero: null, fecha: null, hora: null, clientes: [] };
let ultimoPedidoHorarios = 0; // descarta respuestas viejas si el usuario cambia de día rápido

async function iniciarReserva() {
  $('reservar').hidden = false;
  cargando($('opciones-servicio'));
  try {
    const [servicios, peluqueros, clientes] = await Promise.all([
      api.get('/servicios'),
      api.get('/peluqueros'),
      usuario.rol === 'ADMIN' ? api.get('/usuarios?rol=CLIENTE') : Promise.resolve([]),
    ]);
    reserva.clientes = clientes.filter((c) => c.activo);

    renderOpciones($('opciones-servicio'), servicios, (s) => [
      el('span', { class: 'opcion-titulo' }, s.nombre),
      s.descripcion && el('span', { class: 'opcion-detalle' }, s.descripcion),
      el('span', { class: 'opcion-meta' }, `${formato.duracion(s.duracionMinutos)} · ${formato.precio(s.precio)}`),
    ], elegirServicio);

    renderOpciones($('opciones-peluquero'), peluqueros.filter((p) => p.activo), (p) => [
      el('span', { class: 'opcion-titulo' }, p.nombre),
      p.especialidad && el('span', { class: 'opcion-detalle' }, p.especialidad),
      el('span', { class: 'opcion-meta' }, resumenHorarios(p.horarios).join(' · ')),
    ], elegirPeluquero);

    refrescar();
    if (location.hash === '#reservar') $('reservar').scrollIntoView();
  } catch (error) {
    reemplazar($('opciones-servicio'), bloqueError(error));
  }
}

/** Botones de opción única (aria-pressed indica cuál está elegido). */
function renderOpciones(contenedor, items, contenido, alElegir) {
  if (!items.length) {
    reemplazar(contenedor, estadoVacio('No hay opciones disponibles por ahora.'));
    return;
  }
  const botones = items.map((item) => {
    const b = el('button', { type: 'button', class: 'opcion', 'aria-pressed': 'false' }, contenido(item));
    b.addEventListener('click', () => {
      botones.forEach((otro) => otro.setAttribute('aria-pressed', String(otro === b)));
      alElegir(item);
    });
    return b;
  });
  reemplazar(contenedor, botones);
}

const trabaja = (peluquero, fecha) => peluquero.horarios.some((h) => h.diaSemana === diaSemanaISO(fecha));

function elegirServicio(servicio) {
  reserva.servicio = servicio;
  reserva.hora = null;
  refrescar();
  irAlPaso('paso-peluquero');
}

function elegirPeluquero(peluquero) {
  reserva.peluquero = peluquero;
  reserva.hora = null;
  if (reserva.fecha && !trabaja(peluquero, reserva.fecha)) reserva.fecha = null;
  refrescar();
  irAlPaso('paso-horario');
}

function elegirFecha(fecha) {
  reserva.fecha = fecha;
  reserva.hora = null;
  marcarElegido($('opciones-dia'), fecha);
  cargarHorarios();
  renderResumen();
  actualizarPasos();
}

function elegirHora(hora) {
  reserva.hora = hora;
  marcarElegido($('opciones-hora'), hora);
  renderResumen();
  actualizarPasos();
  irAlPaso('paso-confirmar');
}

function marcarElegido(contenedor, valor) {
  contenedor.querySelectorAll('[data-valor]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.valor === valor)));
}

/** En celular, al elegir algo se acerca el paso siguiente a la vista. */
function irAlPaso(id) {
  $(id).scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

function refrescar() {
  const { servicio, peluquero } = reserva;
  // Al elegir peluquero se preselecciona su primer día de atención.
  if (servicio && peluquero && !reserva.fecha) {
    reserva.fecha = proximosDias().find((f) => trabaja(peluquero, f)) ?? null;
  }
  actualizarPasos();
  renderDias();
  cargarHorarios();
  renderResumen();
}

/** Un paso se bloquea (inert: no se puede enfocar ni clickear) hasta completar el anterior. */
function actualizarPasos() {
  const bloquear = (id, bloqueado) => {
    $(id).classList.toggle('paso--bloqueado', bloqueado);
    $(id).inert = bloqueado;
  };
  bloquear('paso-peluquero', !reserva.servicio);
  bloquear('paso-horario', !reserva.servicio || !reserva.peluquero);
  bloquear('paso-confirmar', !reserva.hora);
}

const proximosDias = () => Array.from({ length: DIAS_A_OFRECER }, (_, i) => sumarDias(hoyISO(), i));

function renderDias() {
  const contenedor = $('opciones-dia');
  if (!reserva.servicio || !reserva.peluquero) {
    reemplazar(contenedor);
    return;
  }
  const hoy = hoyISO();
  reemplazar(contenedor, proximosDias().map((fecha) => {
    const atiende = trabaja(reserva.peluquero, fecha);
    return el('button', {
      type: 'button',
      class: 'chip-dia',
      'data-valor': fecha,
      'aria-pressed': String(fecha === reserva.fecha),
      'aria-label': `${formato.fechaLarga(fecha)}${atiende ? '' : ' (no atiende)'}`,
      disabled: !atiende,
      onclick: () => elegirFecha(fecha),
    },
    el('span', { class: 'chip-dia-semana' }, fecha === hoy ? 'Hoy' : formato.diaCorto(fecha)),
    el('span', { class: 'chip-dia-numero' }, aFecha(fecha).getDate()),
    el('span', { class: 'chip-dia-mes' }, formato.mesCorto(fecha)));
  }));
}

async function cargarHorarios() {
  const contenedor = $('opciones-hora');
  const { servicio, peluquero, fecha } = reserva;
  if (!servicio || !peluquero) {
    reemplazar(contenedor, el('p', { class: 'ayuda' }, 'Primero elegí el servicio y el peluquero.'));
    return;
  }
  if (!fecha) {
    reemplazar(contenedor, el('p', { class: 'ayuda' }, 'Elegí un día para ver los horarios libres.'));
    return;
  }

  const pedido = ++ultimoPedidoHorarios;
  cargando(contenedor, 'Buscando horarios libres…');
  try {
    const respuesta = await api.get('/disponibilidad' + query({ peluqueroId: peluquero.id, servicioId: servicio.id, fecha }));
    if (pedido !== ultimoPedidoHorarios) return;
    if (!respuesta.horarios.length) {
      reemplazar(contenedor, estadoVacio('No quedan horarios libres este día.', 'Probá con otra fecha o con otro peluquero.'));
      return;
    }
    const grupos = [
      ['Mañana', respuesta.horarios.filter((h) => h < '13:00')],
      ['Tarde', respuesta.horarios.filter((h) => h >= '13:00')],
    ].filter(([, horas]) => horas.length);
    reemplazar(contenedor, grupos.map(([titulo, horas]) =>
      el('div', { class: 'slots-grupo' },
        el('h4', {}, titulo),
        el('div', { class: 'slots' }, horas.map((hora) => el('button', {
          type: 'button', class: 'slot', 'data-valor': hora, 'aria-pressed': String(hora === reserva.hora),
          onclick: () => elegirHora(hora),
        }, hora))))));
  } catch (error) {
    if (pedido === ultimoPedidoHorarios) reemplazar(contenedor, bloqueError(error));
  }
}

function horaFin(hora, minutos) {
  const [h, m] = hora.split(':').map(Number);
  const total = h * 60 + m + minutos;
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

function renderResumen() {
  const contenedor = $('resumen-reserva');
  const { servicio, peluquero, fecha, hora } = reserva;
  if (!hora) {
    reemplazar(contenedor, el('p', { class: 'ayuda' }, 'Cuando elijas un horario vas a ver el resumen acá.'));
    return;
  }

  const dato = (titulo, valor) => [el('dt', {}, titulo), el('dd', {}, valor)];
  const notas = el('textarea', { id: 'reserva-notas', rows: 2, maxlength: 500, placeholder: 'Ej.: quiero mantener el largo' });
  const selectCliente = usuario.rol === 'ADMIN'
    ? el('select', { id: 'reserva-cliente', required: true },
      el('option', { value: '' }, 'Elegí un cliente…'),
      reserva.clientes.map((c) => el('option', { value: c.id }, `${c.nombre} · ${c.email}`)))
    : null;
  const confirmarBoton = el('button', { type: 'submit', class: 'boton boton--grande' }, 'Confirmar turno');

  const form = el('form', { class: 'resumen' },
    el('dl', { class: 'resumen-datos' },
      dato('Servicio', servicio.nombre),
      dato('Peluquero', peluquero.nombre),
      dato('Día', formato.fechaLarga(fecha)),
      dato('Horario', `${hora} a ${horaFin(hora, servicio.duracionMinutos)}`),
      dato('Precio', formato.precio(servicio.precio))),
    selectCliente && el('div', { class: 'campo' }, el('label', { for: 'reserva-cliente' }, 'Cliente'), selectCliente),
    el('div', { class: 'campo' }, el('label', { for: 'reserva-notas' }, 'Notas para el peluquero (opcional)'), notas),
    confirmarBoton);

  form.addEventListener('submit', async (evento) => {
    evento.preventDefault();
    confirmarBoton.disabled = true;
    confirmarBoton.textContent = 'Reservando…';
    try {
      const turno = await api.post('/turnos', {
        servicioId: servicio.id,
        peluqueroId: peluquero.id,
        inicio: `${fecha}T${hora}`,
        notas: notas.value.trim() || null,
        clienteId: selectCliente ? Number(selectCliente.value) : null,
      });
      toast(`¡Listo! Turno reservado: ${formato.fechaLarga(turno.inicio)} a las ${formato.hora(turno.inicio)}.`);
      reserva.hora = null;
      refrescar();
      cargarListado();
    } catch (error) {
      mostrarError(error);
      if (error.status === 409) { // alguien reservó ese horario recién: se actualizan los libres
        reserva.hora = null;
        refrescar();
      } else {
        confirmarBoton.disabled = false;
        confirmarBoton.textContent = 'Confirmar turno';
      }
    }
  });
  reemplazar(contenedor, form);
}

/* =====================================================================
   Listado con filtros
   ===================================================================== */

const filtros = $('filtros');
const listado = $('listado');
let ultimoPedidoListado = 0;

async function iniciarFiltros() {
  filtros.elements.desde.value = hoyISO();
  if (usuario.rol === 'CLIENTE') $('campo-busqueda').hidden = true;
  if (usuario.rol === 'PELUQUERO') {
    $('campo-peluquero').hidden = true;
  } else {
    const peluqueros = await api.get('/peluqueros').catch(() => []);
    $('filtro-peluquero').append(...peluqueros.map((p) => el('option', { value: p.id }, p.nombre)));
  }

  filtros.addEventListener('change', cargarListado);
  filtros.elements.q.addEventListener('input', debounce(cargarListado, 350));
  filtros.addEventListener('submit', (evento) => {
    evento.preventDefault();
    cargarListado();
  });
  // "Limpiar" vuelve los campos a vacío: se ven todos los turnos.
  filtros.addEventListener('reset', () => setTimeout(cargarListado));
}

async function cargarListado() {
  const pedido = ++ultimoPedidoListado;
  const f = filtros.elements;
  cargando(listado);
  try {
    const turnos = await api.get('/turnos' + query({
      desde: f.desde.value,
      hasta: f.hasta.value,
      estado: f.estado.value,
      peluqueroId: f.peluqueroId.value,
      q: f.q.value.trim(),
    }));
    if (pedido !== ultimoPedidoListado) return;

    $('contador').textContent = turnos.length === 1 ? '1 turno' : `${turnos.length} turnos`;
    if (!turnos.length) {
      reemplazar(listado, estadoVacio('No hay turnos con estos filtros.', 'Probá cambiando las fechas o limpiando los filtros.'));
      return;
    }

    const porDia = new Map();
    for (const turno of turnos) {
      const dia = turno.inicio.slice(0, 10);
      porDia.set(dia, [...(porDia.get(dia) ?? []), turno]);
    }
    const hoy = hoyISO();
    reemplazar(listado, [...porDia].map(([dia, delDia]) =>
      el('section', { class: 'dia-grupo' },
        el('h3', { class: 'dia-titulo' }, formato.fechaLarga(dia), dia === hoy && el('span', { class: 'badge badge--hoy' }, 'Hoy')),
        el('div', { class: 'lista-turnos' }, delDia.map((t) => tarjetaTurno(t, usuario, alCambiarTurno))))));
  } catch (error) {
    if (pedido === ultimoPedidoListado) reemplazar(listado, bloqueError(error));
  }
}

function alCambiarTurno() {
  cargarListado();
  if (usuario.rol !== 'PELUQUERO') cargarHorarios(); // un turno cancelado libera su horario
}

if (usuario.rol !== 'PELUQUERO') iniciarReserva();
await iniciarFiltros();
cargarListado();
