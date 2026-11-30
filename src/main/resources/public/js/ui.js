// Utilidades de interfaz compartidas por todas las páginas (sin frameworks).
import { ApiError, cerrarSesion } from './api.js';

/* ------------------------------------------------------------------
   Creación de elementos
   ------------------------------------------------------------------ */

const PROPIEDADES = new Set(['value', 'checked', 'disabled', 'hidden', 'required']);

/**
 * Crea un elemento del DOM:  el('button', { class: 'boton', onclick: guardar }, 'Guardar')
 *
 * Todo el texto se agrega como nodo de texto, nunca con innerHTML. Así, si un usuario
 * se registra con el nombre "<img onerror=...>", se muestra tal cual y no se ejecuta (protección XSS).
 */
export function el(etiqueta, props = {}, ...hijos) {
  const nodo = document.createElement(etiqueta);
  for (const [clave, valor] of Object.entries(props)) {
    if (valor === null || valor === undefined || valor === false) continue;
    if (clave === 'class') nodo.className = valor;
    else if (clave.startsWith('on') && typeof valor === 'function') nodo.addEventListener(clave.slice(2), valor);
    else if (PROPIEDADES.has(clave)) nodo[clave] = valor;
    else nodo.setAttribute(clave, valor === true ? '' : String(valor));
  }
  agregar(nodo, hijos);
  return nodo;
}

/** Reemplaza el contenido de un nodo. Acepta nodos, textos, arrays y null (que se ignora). */
export function reemplazar(nodo, ...hijos) {
  nodo.replaceChildren();
  agregar(nodo, hijos);
}

function agregar(nodo, hijos) {
  for (const hijo of hijos.flat(Infinity)) {
    if (hijo === null || hijo === undefined || hijo === false) continue;
    nodo.append(hijo instanceof Node ? hijo : String(hijo));
  }
}

export const boton = (texto, clase, alHacerClic, extra = {}) =>
  el('button', { type: 'button', class: clase, onclick: alHacerClic, ...extra }, texto);

export const cabeceraSeccion = (titulo, extra = null) =>
  el('div', { class: 'seccion-cabecera' }, el('h2', {}, titulo), extra);

export function debounce(funcion, milisegundos) {
  let espera;
  return (...args) => {
    clearTimeout(espera);
    espera = setTimeout(() => funcion(...args), milisegundos);
  };
}

/* ------------------------------------------------------------------
   Fechas y formatos (la API usa ISO: 2026-12-08, 2026-12-08T09:30)
   ------------------------------------------------------------------ */

export const DIAS = ['', 'Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo'];
export const DIAS_CORTOS = ['', 'Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'];
export const ROLES = { ADMIN: 'Administración', PELUQUERO: 'Peluquero', CLIENTE: 'Cliente' };

/** Convierte "2026-12-08" o "2026-12-08T09:30[:ss]" a Date en hora local, sin desfasajes de zona horaria. */
export function aFecha(iso) {
  const [fecha, hora = '00:00'] = iso.split('T');
  const [anio, mes, dia] = fecha.split('-').map(Number);
  const [hh, mm] = hora.split(':').map(Number);
  return new Date(anio, mes - 1, dia, hh, mm);
}

/** Date -> "2026-12-08" en hora local (toISOString usaría UTC y podría cambiar el día). */
export function fechaISO(fecha) {
  const dosDigitos = (n) => String(n).padStart(2, '0');
  return `${fecha.getFullYear()}-${dosDigitos(fecha.getMonth() + 1)}-${dosDigitos(fecha.getDate())}`;
}

export const hoyISO = () => fechaISO(new Date());

export function sumarDias(iso, dias) {
  const fecha = aFecha(iso);
  fecha.setDate(fecha.getDate() + dias);
  return fechaISO(fecha);
}

/** Día de la semana ISO: 1 = lunes ... 7 = domingo (igual que el backend). */
export function diaSemanaISO(iso) {
  const dia = aFecha(iso).getDay();
  return dia === 0 ? 7 : dia;
}

const capitalizar = (texto) => texto.charAt(0).toUpperCase() + texto.slice(1);
const FMT_LARGA = new Intl.DateTimeFormat('es-AR', { weekday: 'long', day: 'numeric', month: 'long' });
const FMT_DIA = new Intl.DateTimeFormat('es-AR', { weekday: 'short' });
const FMT_MES = new Intl.DateTimeFormat('es-AR', { month: 'short' });
const FMT_FECHA_HORA = new Intl.DateTimeFormat('es-AR', {
  day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
});
const FMT_PRECIO = new Intl.NumberFormat('es-AR', {
  style: 'currency', currency: 'ARS', minimumFractionDigits: 0, maximumFractionDigits: 0,
});
const RELATIVO = new Intl.RelativeTimeFormat('es', { numeric: 'auto' });

export const formato = {
  fechaLarga: (iso) => capitalizar(FMT_LARGA.format(aFecha(iso))),   // "Martes, 8 de diciembre"
  diaCorto: (iso) => FMT_DIA.format(aFecha(iso)).replace('.', ''),     // "mar"
  mesCorto: (iso) => FMT_MES.format(aFecha(iso)).replace('.', ''),     // "dic"
  hora: (iso) => iso.slice(11, 16),                                     // "09:30"
  fechaHora: (iso) => FMT_FECHA_HORA.format(aFecha(iso)),
  precio: (numero) => FMT_PRECIO.format(Number(numero)),               // "$ 8.000"
  duracion(minutos) {
    if (minutos < 60) return `${minutos} min`;
    const resto = minutos % 60;
    return resto ? `${Math.floor(minutos / 60)} h ${resto} min` : `${minutos / 60} h`;
  },
  haceCuanto(iso) {
    const segundos = (aFecha(iso) - Date.now()) / 1000;
    for (const [unidad, tamanio] of [['day', 86400], ['hour', 3600], ['minute', 60]]) {
      if (Math.abs(segundos) >= tamanio) return RELATIVO.format(Math.round(segundos / tamanio), unidad);
    }
    return 'recién';
  },
};

export const iniciales = (nombre) =>
  nombre.split(/\s+/).filter(Boolean).slice(0, 2).map((parte) => parte[0].toUpperCase()).join('');

export const primerNombre = (nombre) => nombre.trim().split(/\s+/)[0];

/**
 * Resume los horarios semanales agrupando días consecutivos iguales:
 * ["Mar a Sáb · 09:00–13:00 y 16:00–20:00"]
 */
export function resumenHorarios(horarios) {
  if (!horarios?.length) return ['Sin horarios cargados'];
  const porDia = new Map();
  const ordenados = [...horarios].sort((a, b) => a.diaSemana - b.diaSemana || a.horaInicio.localeCompare(b.horaInicio));
  for (const h of ordenados) {
    const rango = `${h.horaInicio.slice(0, 5)}–${h.horaFin.slice(0, 5)}`;
    porDia.set(h.diaSemana, porDia.has(h.diaSemana) ? `${porDia.get(h.diaSemana)} y ${rango}` : rango);
  }
  const grupos = [];
  for (const [dia, rangos] of porDia) {
    const ultimo = grupos.at(-1);
    if (ultimo && ultimo.hasta === dia - 1 && ultimo.rangos === rangos) ultimo.hasta = dia;
    else grupos.push({ desde: dia, hasta: dia, rangos });
  }
  return grupos.map(({ desde, hasta, rangos }) =>
    `${desde === hasta ? DIAS_CORTOS[desde] : `${DIAS_CORTOS[desde]} a ${DIAS_CORTOS[hasta]}`} · ${rangos}`);
}

/* ------------------------------------------------------------------
   Componentes chicos
   ------------------------------------------------------------------ */

const ESTADOS = { PENDIENTE: 'Pendiente', COMPLETADO: 'Completado', CANCELADO: 'Cancelado' };

export const badgeEstado = (estado) =>
  el('span', { class: `badge badge--${estado.toLowerCase()}` }, ESTADOS[estado] ?? estado);

export const badgeRol = (rol) =>
  el('span', { class: `badge badge--rol-${rol.toLowerCase()}` }, ROLES[rol] ?? rol);

export const badgeActivo = (activo) =>
  el('span', { class: `badge badge--${activo ? 'activo' : 'inactivo'}` }, activo ? 'Activo' : 'Inactivo');

export const tarjetasStats = (items) =>
  items.map(([etiqueta, valor]) =>
    el('div', { class: 'stat' }, el('span', { class: 'stat-valor' }, valor), el('span', { class: 'stat-etiqueta' }, etiqueta)));

export function estadoVacio(titulo, detalle = null, accion = null) {
  return el('div', { class: 'vacio' },
    el('p', { class: 'vacio-titulo' }, titulo),
    detalle && el('p', {}, detalle),
    accion);
}

export const bloqueError = (error) =>
  el('div', { class: 'vacio vacio--error', role: 'alert' }, el('p', {}, textoError(error)));

export function cargando(contenedor, texto = 'Cargando…') {
  reemplazar(contenedor, el('div', { class: 'cargando', role: 'status' },
    el('span', { class: 'spinner', 'aria-hidden': 'true' }), texto));
}

/** Muestra "cargando", espera el contenido y lo pone; si falla, muestra el error en el mismo lugar. */
export async function cargarEn(contenedor, obtenerContenido) {
  cargando(contenedor);
  try {
    reemplazar(contenedor, await obtenerContenido());
  } catch (error) {
    reemplazar(contenedor, bloqueError(error));
  }
}

/** Tabla que en celular se transforma en tarjetas (cada celda muestra su título con data-etiqueta). */
export function tabla(columnas, filas) {
  return el('div', { class: 'tabla-contenedor' },
    el('table', { class: 'tabla' },
      el('thead', {}, el('tr', {}, columnas.map((c) => el('th', { scope: 'col', class: c.clase }, c.titulo)))),
      el('tbody', {}, filas.map((fila) =>
        el('tr', {}, columnas.map((c) => el('td', { 'data-etiqueta': c.titulo, class: c.clase }, c.celda(fila))))))));
}

/* ------------------------------------------------------------------
   Mensajes
   ------------------------------------------------------------------ */

export function textoError(error) {
  if (error instanceof ApiError) {
    return error.detalles.length ? `${error.mensaje} ${error.detalles.join(' ')}` : error.mensaje;
  }
  console.error(error);
  return 'Ocurrió un error inesperado.';
}

export function mostrarErrorEn(contenedor, error) {
  const esApi = error instanceof ApiError;
  reemplazar(contenedor,
    el('p', {}, esApi ? error.mensaje : 'Ocurrió un error inesperado.'),
    esApi && error.detalles.length ? el('ul', {}, error.detalles.map((d) => el('li', {}, d))) : null);
  contenedor.hidden = false;
}

let contenedorToasts;

export function toast(mensaje, tipo = 'ok') {
  contenedorToasts ??= document.body.appendChild(el('div', { class: 'toasts', role: 'status', 'aria-live': 'polite' }));
  const aviso = el('div', { class: `toast toast--${tipo}` }, mensaje);
  contenedorToasts.append(aviso);
  setTimeout(() => {
    aviso.classList.add('toast--saliendo');
    setTimeout(() => aviso.remove(), 300);
  }, tipo === 'error' ? 6000 : 3500);
}

export const mostrarError = (error) => toast(textoError(error), 'error');

/* ------------------------------------------------------------------
   Diálogos (elemento <dialog> nativo: accesible y sin librerías)
   ------------------------------------------------------------------ */

/** Pregunta de confirmación. Devuelve una promesa con true/false. */
export function confirmar({ titulo, mensaje = '', textoAceptar = 'Aceptar', textoCancelar = 'Volver', peligro = false }) {
  return new Promise((resolve) => {
    const aceptar = el('button', { type: 'submit', value: 'si', class: peligro ? 'boton boton--peligro' : 'boton' }, textoAceptar);
    const dialogo = el('dialog', { class: 'modal modal--chico' },
      el('form', { method: 'dialog', class: 'form' },
        el('h2', {}, titulo),
        mensaje && el('p', { class: 'modal-mensaje' }, mensaje),
        el('div', { class: 'modal-acciones' },
          el('button', { type: 'submit', value: 'no', class: 'boton boton--secundario' }, textoCancelar),
          aceptar)));
    dialogo.addEventListener('close', () => {
      resolve(dialogo.returnValue === 'si');
      dialogo.remove();
    });
    document.body.append(dialogo);
    dialogo.showModal();
    aceptar.focus();
  });
}

let contadorCampos = 0;

/**
 * Formulario en un modal, armado a partir de una lista de campos:
 *   { nombre, etiqueta, tipo: 'text'|'email'|'number'|'select'|'textarea'|'checkbox'|'password'|'custom',
 *     requerido, ancho: 'medio', opciones: [{ valor, etiqueta }], ayuda, atributos: { min, maxlength... } }
 * alEnviar(datos) se llama al guardar: si lanza un error, se muestra en el formulario y el modal sigue abierto.
 * Devuelve una promesa con lo que devolvió alEnviar, o null si se canceló.
 */
export function formularioModal({ titulo, descripcion = null, campos, valores = {}, textoEnviar = 'Guardar', alEnviar }) {
  return new Promise((resolve) => {
    let resultado = null;
    const lectores = new Map();
    const nodos = campos.map((campo) => {
      const { nodo, leer } = crearCampo(campo, valores[campo.nombre]);
      lectores.set(campo.nombre, leer);
      return nodo;
    });
    const error = el('div', { class: 'form-error', role: 'alert', hidden: true });
    const enviar = el('button', { type: 'submit', class: 'boton' }, textoEnviar);
    const cancelar = boton('Cancelar', 'boton boton--secundario', () => dialogo.close());
    const form = el('form', { class: 'form' },
      el('h2', {}, titulo),
      descripcion && el('p', { class: 'modal-mensaje' }, descripcion),
      error,
      el('div', { class: 'form-grilla' }, nodos),
      el('div', { class: 'modal-acciones' }, cancelar, enviar));
    const dialogo = el('dialog', { class: 'modal', 'aria-label': titulo }, form);

    form.addEventListener('submit', async (evento) => {
      evento.preventDefault();
      const datos = Object.fromEntries([...lectores].map(([nombre, leer]) => [nombre, leer()]));
      error.hidden = true;
      enviar.disabled = true;
      try {
        resultado = (await alEnviar(datos)) ?? true;
        dialogo.close();
      } catch (e) {
        mostrarErrorEn(error, e);
        error.scrollIntoView({ block: 'nearest' });
      } finally {
        enviar.disabled = false;
      }
    });
    dialogo.addEventListener('close', () => {
      dialogo.remove();
      resolve(resultado);
    });
    document.body.append(dialogo);
    dialogo.showModal();
  });
}

function crearCampo(campo, valor) {
  const clase = `campo${campo.ancho === 'medio' ? ' campo--medio' : ''}`;
  const ayuda = campo.ayuda ? el('small', { class: 'ayuda' }, campo.ayuda) : null;

  if (campo.tipo === 'custom') {
    const { nodo, leer } = campo.crear(valor);
    return { nodo: el('div', { class: clase }, el('span', { class: 'campo-etiqueta' }, campo.etiqueta), nodo, ayuda), leer };
  }

  const id = `campo-${campo.nombre}-${++contadorCampos}`;
  const comunes = { id, name: campo.nombre, required: campo.requerido, disabled: campo.deshabilitado, ...campo.atributos };

  if (campo.tipo === 'checkbox') {
    const input = el('input', { type: 'checkbox', ...comunes, checked: Boolean(valor) });
    return { nodo: el('label', { class: `${clase} check`, for: id }, input, el('span', {}, campo.etiqueta)), leer: () => input.checked };
  }

  let control;
  if (campo.tipo === 'select') {
    control = el('select', comunes, campo.opciones.map((o) => el('option', { value: o.valor }, o.etiqueta)));
    control.value = String(valor ?? campo.opciones[0]?.valor ?? '');
  } else if (campo.tipo === 'textarea') {
    control = el('textarea', { rows: 3, ...comunes, value: valor ?? '' });
  } else {
    control = el('input', { type: campo.tipo ?? 'text', ...comunes, value: valor ?? '' });
  }

  const leer = () => {
    if (campo.tipo === 'password') return control.value === '' ? null : control.value; // nunca recortar contraseñas
    const texto = control.value.trim();
    if (texto === '') return null;
    return campo.tipo === 'number' ? Number(texto) : texto;
  };

  return {
    nodo: el('div', { class: clase },
      el('label', { for: id }, campo.etiqueta, campo.requerido ? el('span', { class: 'requerido', 'aria-hidden': 'true' }, ' *') : null),
      control,
      ayuda),
    leer,
  };
}

/* ------------------------------------------------------------------
   Encabezado común de las páginas internas
   ------------------------------------------------------------------ */

export function renderEncabezado(usuario, paginaActiva) {
  const enlaces = [
    { clave: 'panel', href: 'panel.html', texto: 'Inicio' },
    { clave: 'turnos', href: 'turnos.html', texto: usuario.rol === 'CLIENTE' ? 'Mis turnos' : 'Turnos' },
  ];
  reemplazar(document.getElementById('nav'), enlaces.map((e) =>
    el('a', { href: e.href, 'aria-current': e.clave === paginaActiva ? 'page' : null }, e.texto)));

  reemplazar(document.getElementById('usuario-menu'),
    el('span', { class: 'avatar', 'aria-hidden': 'true' }, iniciales(usuario.nombre)),
    el('span', { class: 'usuario-datos' },
      el('span', { class: 'usuario-nombre' }, usuario.nombre),
      el('span', { class: 'usuario-rol' }, ROLES[usuario.rol])),
    boton('Salir', 'boton boton--fantasma boton--chico', cerrarSesion));
}
