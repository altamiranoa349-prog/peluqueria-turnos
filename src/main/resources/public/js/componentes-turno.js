// Tarjeta de turno reutilizada por los paneles y la pantalla de turnos.
import { api } from './api.js';
import { aFecha, badgeEstado, boton, confirmar, el, formato, mostrarError, toast } from './ui.js';

/**
 * @param turno     turno tal como lo devuelve la API
 * @param usuario   usuario logueado (define qué se muestra y qué botones aparecen)
 * @param alCambiar se llama después de cancelar o completar, para recargar la vista
 */
export function tarjetaTurno(turno, usuario, alCambiar) {
  return el('article', { class: `turno turno--${turno.estado.toLowerCase()}` },
    el('div', { class: 'turno-fecha', 'aria-hidden': 'true' },
      el('span', { class: 'turno-dia-semana' }, formato.diaCorto(turno.inicio)),
      el('span', { class: 'turno-dia' }, aFecha(turno.inicio).getDate()),
      el('span', { class: 'turno-mes' }, formato.mesCorto(turno.inicio))),
    el('div', { class: 'turno-cuerpo' },
      el('div', { class: 'turno-titulo' }, el('h3', {}, turno.servicioNombre), badgeEstado(turno.estado)),
      el('p', { class: 'turno-hora' },
        el('time', { datetime: turno.inicio, title: formato.fechaLarga(turno.inicio) },
          `${formato.hora(turno.inicio)} a ${formato.hora(turno.fin)}`),
        el('span', { class: 'separador', 'aria-hidden': 'true' }, '·'),
        formato.precio(turno.precio)),
      el('p', { class: 'turno-persona' }, descripcionPersonas(turno, usuario)),
      turno.notas && el('p', { class: 'turno-notas' }, `“${turno.notas}”`)),
    acciones(turno, usuario, alCambiar));
}

function descripcionPersonas(turno, usuario) {
  if (usuario.rol === 'CLIENTE') return `Con ${turno.peluqueroNombre}`;
  if (usuario.rol === 'PELUQUERO') return `Cliente: ${turno.clienteNombre}`;
  return `${turno.clienteNombre} · con ${turno.peluqueroNombre}`;
}

/**
 * Los botones reflejan las mismas reglas que el backend (que es quien realmente decide):
 * - completar: peluquero o admin, solo si el turno ya empezó
 * - cancelar: el cliente solo turnos futuros; peluquero y admin, cualquiera pendiente
 */
function acciones(turno, usuario, alCambiar) {
  if (turno.estado !== 'PENDIENTE') return null;
  const yaEmpezo = aFecha(turno.inicio) <= new Date();
  const botones = [];
  if (usuario.rol !== 'CLIENTE' && yaEmpezo) {
    botones.push(boton('Completar', 'boton boton--ok boton--chico', () => cambiarEstado(turno, 'completar', alCambiar)));
  }
  if (usuario.rol !== 'CLIENTE' || !yaEmpezo) {
    botones.push(boton('Cancelar', 'boton boton--secundario boton--chico', () => cambiarEstado(turno, 'cancelar', alCambiar)));
  }
  return botones.length ? el('div', { class: 'turno-acciones' }, botones) : null;
}

const TEXTOS = {
  cancelar: { titulo: '¿Cancelar este turno?', aceptar: 'Sí, cancelar', exito: 'Turno cancelado.', peligro: true },
  completar: { titulo: '¿Marcar el turno como completado?', aceptar: 'Completar', exito: 'Turno completado.', peligro: false },
};

async function cambiarEstado(turno, accion, alCambiar) {
  const textos = TEXTOS[accion];
  const confirmado = await confirmar({
    titulo: textos.titulo,
    mensaje: `${turno.servicioNombre} · ${formato.fechaLarga(turno.inicio)} a las ${formato.hora(turno.inicio)}.`,
    textoAceptar: textos.aceptar,
    peligro: textos.peligro,
  });
  if (!confirmado) return;
  try {
    await api.patch(`/turnos/${turno.id}/${accion}`);
    toast(textos.exito);
  } catch (error) {
    mostrarError(error);
  }
  alCambiar?.(); // se recarga igual: si falló por un cambio de otra persona, se ve el estado real
}
