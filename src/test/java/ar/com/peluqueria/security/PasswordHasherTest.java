package ar.com.peluqueria.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Hash de contraseñas (BCrypt)")
class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    @DisplayName("el hash no contiene la contraseña y se verifica correctamente")
    void hasheaYVerifica() {
        String hash = hasher.hashear("Clave1234");

        assertFalse(hash.contains("Clave1234"));
        assertTrue(hash.startsWith("$2a$12$"), "BCrypt con costo 12");
        assertTrue(hasher.verificar("Clave1234", hash));
        assertFalse(hasher.verificar("clave1234", hash), "distingue mayúsculas");
    }

    @Test
    @DisplayName("la misma contraseña genera hashes distintos (sal aleatoria)")
    void salAleatoria() {
        assertNotEquals(hasher.hashear("Clave1234"), hasher.hashear("Clave1234"));
    }

    @Test
    @DisplayName("un hash con formato inválido no rompe: simplemente no coincide")
    void hashInvalido() {
        assertFalse(hasher.verificar("Clave1234", "esto-no-es-un-hash"));
    }
}
