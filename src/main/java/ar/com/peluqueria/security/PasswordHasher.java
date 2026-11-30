package ar.com.peluqueria.security;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Hash de contraseñas con BCrypt: incluye una sal aleatoria por contraseña y es lento
 * a propósito (costo 12 ≈ 250 ms), lo que vuelve muy caro un ataque de fuerza bruta.
 * Nota: BCrypt solo usa los primeros 72 bytes, por eso se limita el largo de la contraseña.
 */
public class PasswordHasher {

    private static final int COSTO = 12;

    public String hashear(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt(COSTO));
    }

    public boolean verificar(String password, String hash) {
        try {
            return BCrypt.checkpw(password, hash);
        } catch (IllegalArgumentException e) {
            return false; // hash con formato inválido
        }
    }
}
