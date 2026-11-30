package ar.com.peluqueria.config;

/**
 * Configuración de la aplicación, leída de variables de entorno.
 * Ninguna credencial queda escrita en el código: si falta una variable obligatoria,
 * la aplicación no arranca y avisa cuál es.
 */
public record AppConfig(
        int puerto,
        String dbUrl,
        String dbUsuario,
        String dbPassword,
        boolean cookieSegura,
        int minutosSesion,
        String directorioEstatico) {

    public static AppConfig desdeEntorno() {
        return new AppConfig(
                entero("PORT", 8080),
                requerida("DB_URL"),
                requerida("DB_USER"),
                requerida("DB_PASSWORD"),
                Boolean.parseBoolean(opcional("COOKIE_SECURE", "false")),
                entero("SESSION_TIMEOUT_MINUTES", 480),
                // Solo para desarrollo: sirve el frontend desde una carpeta para ver cambios sin recompilar.
                opcional("STATIC_DIR", null));
    }

    private static String requerida(String nombre) {
        String valor = System.getenv(nombre);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Falta la variable de entorno obligatoria " + nombre);
        }
        return valor;
    }

    private static String opcional(String nombre, String porDefecto) {
        String valor = System.getenv(nombre);
        return (valor == null || valor.isBlank()) ? porDefecto : valor;
    }

    private static int entero(String nombre, int porDefecto) {
        String valor = opcional(nombre, String.valueOf(porDefecto));
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("La variable " + nombre + " debe ser un número entero: " + valor);
        }
    }

    /** Se redefine para que la contraseña nunca aparezca en un log. */
    @Override
    public String toString() {
        return "AppConfig[puerto=" + puerto + ", dbUrl=" + dbUrl + ", dbUsuario=" + dbUsuario
                + ", cookieSegura=" + cookieSegura + ", minutosSesion=" + minutosSesion
                + (directorioEstatico != null ? ", directorioEstatico=" + directorioEstatico : "") + "]";
    }
}
