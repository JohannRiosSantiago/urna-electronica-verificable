package pe.uni.fiee.urna.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Validaciones de entrada (no necesitan base de datos). */
class AuthServiceValidacionTest {

    @Test
    void codigoUniListaBlanca() {
        assertEquals("20234055K", AuthService.normalizarCodigo(" 20234055k "));
        assertNull(AuthService.normalizarCodigo("2023405K"));
        assertNull(AuthService.normalizarCodigo("20234055K' OR '1'='1"));
        assertNull(AuthService.normalizarCodigo(null));
    }

    @Test
    void politicaDeContrasena() {
        assertThrows(ServicioException.class,
                () -> AuthService.validarPassword("corta".toCharArray(), "corta".toCharArray(), null));
        assertThrows(ServicioException.class,
                () -> AuthService.validarPassword("ClaveLarga123".toCharArray(), "ClaveLarga124".toCharArray(), null));
        assertThrows(ServicioException.class,
                () -> AuthService.validarPassword("x20234055Kx99".toCharArray(), "x20234055Kx99".toCharArray(), "20234055K"));
        assertDoesNotThrow(
                () -> AuthService.validarPassword("ClaveLarga123".toCharArray(), "ClaveLarga123".toCharArray(), "20234055K"));
    }
}
