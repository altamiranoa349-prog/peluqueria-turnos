// Punto de entrada del panel: verifica la sesión y carga solo el módulo del rol del usuario.
import { requerirSesion } from './api.js';
import { renderEncabezado } from './ui.js';

const PANELES = {
  ADMIN: () => import('./panel-admin.js'),
  PELUQUERO: () => import('./panel-peluquero.js'),
  CLIENTE: () => import('./panel-cliente.js'),
};

const usuario = await requerirSesion();
renderEncabezado(usuario, 'panel');

const { iniciar } = await PANELES[usuario.rol]();
iniciar(document.getElementById('contenido'), usuario);
