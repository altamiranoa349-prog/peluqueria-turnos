// Panel del CLIENTE: próximos turnos (con opción de cancelar) e historial.
import { api } from './api.js';
import { aFecha, bloqueError, cabeceraSeccion, cargando, el, estadoVacio, primerNombre, reemplazar } from './ui.js';
import { tarjetaTurno } from './componentes-turno.js';

const MAXIMO_HISTORIAL = 6;

export function iniciar(main, usuario) {
  const proximos = el('div', { class: 'lista-turnos' });
  const historial = el('div', { class: 'lista-turnos' });

  reemplazar(main,
    el('section', { class: 'bienvenida' },
      el('div', {},
        el('h1', {}, `Hola, ${primerNombre(usuario.nombre)}`),
        el('p', { class: 'subtitulo' }, '¿Te toca un corte? Reservá en menos de un minuto.')),
      el('a', { class: 'boton boton--grande', href: 'turnos.html#reservar' }, 'Sacar turno')),
    el('section', { class: 'seccion' }, cabeceraSeccion('Próximos turnos'), proximos),
    el('section', { class: 'seccion' },
      cabeceraSeccion('Historial', el('a', { class: 'enlace', href: 'turnos.html' }, 'Ver todos')),
      historial));

  async function cargar() {
    cargando(proximos);
    cargando(historial);
    try {
      // Una sola consulta: el backend ya devuelve solo los turnos de este cliente.
      const turnos = await api.get('/turnos');
      const ahora = new Date();
      const futuros = turnos.filter((t) => t.estado === 'PENDIENTE' && aFecha(t.inicio) > ahora);
      const pasados = turnos.filter((t) => !futuros.includes(t)).reverse().slice(0, MAXIMO_HISTORIAL);

      reemplazar(proximos, futuros.length
        ? futuros.map((t) => tarjetaTurno(t, usuario, cargar))
        : estadoVacio('No tenés turnos reservados',
          'Elegí servicio, peluquero y horario en pocos pasos.',
          el('a', { class: 'boton', href: 'turnos.html#reservar' }, 'Sacar turno')));
      reemplazar(historial, pasados.length
        ? pasados.map((t) => tarjetaTurno(t, usuario, cargar))
        : estadoVacio('Todavía no tenés turnos anteriores.'));
    } catch (error) {
      reemplazar(proximos, bloqueError(error));
      reemplazar(historial);
    }
  }

  cargar();
}
