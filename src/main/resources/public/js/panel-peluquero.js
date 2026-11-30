// Panel del PELUQUERO: su agenda día por día, los turnos que quedaron sin cerrar y sus horarios.
import { api, query } from './api.js';
import {
  aFecha, bloqueError, boton, cabeceraSeccion, cargando, el, estadoVacio, formato, hoyISO,
  mostrarError, primerNombre, reemplazar, resumenHorarios, sumarDias, tarjetasStats,
} from './ui.js';
import { tarjetaTurno } from './componentes-turno.js';

export function iniciar(main, usuario) {
  let fecha = hoyISO();
  let ultimoPedido = 0; // si el usuario cambia de día rápido, se descartan las respuestas viejas

  const inputFecha = el('input', { type: 'date', value: fecha, 'aria-label': 'Día de la agenda' });
  inputFecha.addEventListener('change', () => inputFecha.value && irA(inputFecha.value));
  const tituloDia = el('h2', { class: 'agenda-dia' });
  const stats = el('div', { class: 'stats' });
  const agenda = el('div', { class: 'lista-turnos' });
  const sinCerrar = el('div', { class: 'lista-turnos' });
  const seccionSinCerrar = el('section', { class: 'seccion seccion--destacada', hidden: true },
    cabeceraSeccion('Pendientes de cerrar',
      el('p', { class: 'seccion-ayuda' }, 'Turnos que ya pasaron y siguen pendientes. Marcalos como completados o cancelados.')),
    sinCerrar);
  const horarios = el('div', { class: 'horario-semanal' });

  reemplazar(main,
    el('div', { class: 'encabezado-pagina' },
      el('h1', {}, 'Mi agenda'),
      el('p', { class: 'subtitulo' }, `Hola, ${primerNombre(usuario.nombre)}. Estos son tus turnos.`)),
    seccionSinCerrar,
    el('section', { class: 'seccion' },
      el('div', { class: 'agenda-navegacion' },
        boton('←', 'boton boton--secundario boton-icono', () => irA(sumarDias(fecha, -1)), { 'aria-label': 'Día anterior' }),
        inputFecha,
        boton('→', 'boton boton--secundario boton-icono', () => irA(sumarDias(fecha, 1)), { 'aria-label': 'Día siguiente' }),
        boton('Hoy', 'boton boton--fantasma', () => irA(hoyISO()))),
      tituloDia,
      stats,
      agenda),
    el('section', { class: 'seccion' }, cabeceraSeccion('Mis horarios de atención'), horarios));

  function irA(nuevaFecha) {
    fecha = nuevaFecha;
    inputFecha.value = nuevaFecha;
    cargarDia();
  }

  async function cargarDia() {
    const pedido = ++ultimoPedido;
    tituloDia.textContent = formato.fechaLarga(fecha) + (fecha === hoyISO() ? ' · Hoy' : '');
    cargando(agenda);
    try {
      const turnos = await api.get('/turnos' + query({ desde: fecha, hasta: fecha }));
      if (pedido !== ultimoPedido) return;
      const activos = turnos.filter((t) => t.estado !== 'CANCELADO');
      const contar = (estado) => turnos.filter((t) => t.estado === estado).length;
      reemplazar(stats, tarjetasStats([
        ['Turnos', activos.length],
        ['Pendientes', contar('PENDIENTE')],
        ['Completados', contar('COMPLETADO')],
        ['Total del día', formato.precio(activos.reduce((suma, t) => suma + Number(t.precio), 0))],
      ]));
      reemplazar(agenda, turnos.length
        ? turnos.map((t) => tarjetaTurno(t, usuario, recargar))
        : estadoVacio('No tenés turnos este día.', 'Usá las flechas para ver otros días.'));
    } catch (error) {
      if (pedido === ultimoPedido) reemplazar(agenda, bloqueError(error));
    }
  }

  async function cargarSinCerrar() {
    const turnos = await api.get('/turnos' + query({ estado: 'PENDIENTE', hasta: hoyISO() }));
    const vencidos = turnos.filter((t) => aFecha(t.inicio) <= new Date());
    seccionSinCerrar.hidden = vencidos.length === 0;
    reemplazar(sinCerrar, vencidos.map((t) => tarjetaTurno(t, usuario, recargar)));
  }

  function recargar() {
    cargarDia();
    cargarSinCerrar().catch(mostrarError);
  }

  async function cargarHorarios() {
    const peluquero = await api.get(`/peluqueros/${usuario.peluqueroId}`);
    reemplazar(horarios, resumenHorarios(peluquero.horarios).map((texto) => el('span', { class: 'chip' }, texto)));
  }

  recargar();
  cargarHorarios().catch((error) => reemplazar(horarios, bloqueError(error)));
}
