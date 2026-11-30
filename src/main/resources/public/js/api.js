// Cliente de la API: un único lugar donde se hace fetch, se interpreta la respuesta
// y se convierten los errores HTTP en excepciones con el mensaje que manda el backend.

export class ApiError extends Error {
  constructor(status, mensaje, detalles = []) {
    super(mensaje);
    this.status = status;
    this.mensaje = mensaje;
    this.detalles = detalles;
  }
}

async function pedir(metodo, ruta, cuerpo) {
  const opciones = {
    method: metodo,
    headers: { Accept: 'application/json' },
    credentials: 'same-origin', // la cookie de sesión (HttpOnly) viaja sola; JS nunca la ve
  };
  if (cuerpo !== undefined) {
    opciones.headers['Content-Type'] = 'application/json';
    opciones.body = JSON.stringify(cuerpo);
  }

  let respuesta;
  try {
    respuesta = await fetch(`/api${ruta}`, opciones);
  } catch {
    throw new ApiError(0, 'No se pudo conectar con el servidor. Revisá tu conexión.');
  }

  const datos = await respuesta.json().catch(() => null);
  if (!respuesta.ok) {
    // Sesión vencida en medio del uso: volver al login avisando por qué.
    if (respuesta.status === 401 && !ruta.startsWith('/auth/')) {
      location.replace('index.html?expirada=1');
    }
    throw new ApiError(respuesta.status, datos?.mensaje ?? 'Ocurrió un error inesperado.', datos?.detalles ?? []);
  }
  return datos;
}

export const api = {
  get: (ruta) => pedir('GET', ruta),
  post: (ruta, cuerpo = {}) => pedir('POST', ruta, cuerpo),
  put: (ruta, cuerpo) => pedir('PUT', ruta, cuerpo),
  patch: (ruta) => pedir('PATCH', ruta),
  del: (ruta) => pedir('DELETE', ruta),
};

/** Arma "?a=1&b=2" ignorando los valores vacíos. URLSearchParams se encarga de codificar. */
export function query(parametros) {
  const params = new URLSearchParams();
  for (const [clave, valor] of Object.entries(parametros)) {
    if (valor !== null && valor !== undefined && valor !== '') params.append(clave, valor);
  }
  const texto = params.toString();
  return texto ? `?${texto}` : '';
}

/**
 * Devuelve el usuario logueado o redirige al login.
 * Si no hay sesión devuelve una promesa que nunca se resuelve, así la página
 * deja de ejecutarse mientras el navegador cambia de pantalla.
 */
export async function requerirSesion() {
  try {
    return await api.get('/auth/yo');
  } catch {
    location.replace('index.html');
    return new Promise(() => {});
  }
}

export async function cerrarSesion() {
  try {
    await api.post('/auth/logout');
  } finally {
    location.replace('index.html');
  }
}
