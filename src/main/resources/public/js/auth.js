// Pantalla de acceso: login, registro y usuarios de prueba.
import { api, ApiError } from './api.js';
import { mostrarErrorEn } from './ui.js';

// Si ya hay una sesión abierta, no tiene sentido mostrar el login.
api.get('/auth/yo').then(() => location.replace('panel.html'), () => {});

const formLogin = document.getElementById('form-login');
const formRegistro = document.getElementById('form-registro');
const pestanas = {
  ingresar: { tab: document.getElementById('tab-ingresar'), form: formLogin },
  registro: { tab: document.getElementById('tab-registro'), form: formRegistro },
};

if (new URLSearchParams(location.search).has('expirada')) {
  document.getElementById('aviso-sesion').hidden = false;
}

function mostrarPestana(nombre) {
  for (const [clave, { tab, form }] of Object.entries(pestanas)) {
    const activa = clave === nombre;
    tab.setAttribute('aria-selected', String(activa));
    form.hidden = !activa;
  }
  pestanas[nombre].form.querySelector('input').focus();
}
pestanas.ingresar.tab.addEventListener('click', () => mostrarPestana('ingresar'));
pestanas.registro.tab.addEventListener('click', () => mostrarPestana('registro'));

/** Maneja el envío: deshabilita el botón, llama a la API y muestra los errores dentro del formulario. */
function alEnviar(form, accion) {
  const error = form.querySelector('.form-error');
  const botonEnviar = form.querySelector('[type=submit]');
  const textoOriginal = botonEnviar.textContent;

  form.addEventListener('submit', async (evento) => {
    evento.preventDefault();
    error.hidden = true;
    botonEnviar.disabled = true;
    botonEnviar.textContent = 'Un momento…';
    try {
      await accion(Object.fromEntries(new FormData(form)));
      location.replace('panel.html');
    } catch (e) {
      mostrarErrorEn(error, e);
      botonEnviar.disabled = false;
      botonEnviar.textContent = textoOriginal;
    }
  });
}

alEnviar(formLogin, (datos) => api.post('/auth/login', { email: datos.email, password: datos.password }));

alEnviar(formRegistro, (datos) => {
  if (datos.password !== datos.repetir) {
    throw new ApiError(400, 'Las contraseñas no coinciden.');
  }
  return api.post('/auth/registro', {
    nombre: datos.nombre,
    email: datos.email,
    telefono: datos.telefono || null,
    password: datos.password,
  });
});

// Usuarios de prueba: completan el formulario y entran.
for (const botonDemo of document.querySelectorAll('[data-email]')) {
  botonDemo.addEventListener('click', () => {
    mostrarPestana('ingresar');
    formLogin.elements.email.value = botonDemo.dataset.email;
    formLogin.elements.password.value = botonDemo.dataset.password;
    formLogin.requestSubmit();
  });
}
