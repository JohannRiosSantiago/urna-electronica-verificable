package pe.uni.fiee.urna.crypto;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class AesGcmTest {
    private final byte[] clave = AesGcm.nuevaClave();
    private final byte[] aad = {0, 0, 0, 7};

    @Test
    void idaYVuelta() {
        byte[] msg = "voto: opción 2".getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(msg, AesGcm.descifrar(clave, AesGcm.cifrar(clave, msg, aad), aad));
    }

    @Test
    void ivDistintoEnCadaCifrado() {
        byte[] msg = {1, 2, 3};
        assertFalse(java.util.Arrays.equals(AesGcm.cifrar(clave, msg, aad), AesGcm.cifrar(clave, msg, aad)));
    }

    @Test
    void detectaAlteracion() {
        byte[] c = AesGcm.cifrar(clave, new byte[]{1, 2, 3}, aad);
        c[c.length - 1] ^= 1;
        assertThrows(SecurityException.class, () -> AesGcm.descifrar(clave, c, aad));
    }

    @Test
    void detectaCambioDeContexto() {
        byte[] c = AesGcm.cifrar(clave, new byte[]{1, 2, 3}, aad);
        assertThrows(SecurityException.class, () -> AesGcm.descifrar(clave, c, new byte[]{0, 0, 0, 8}));
    }

    @Test
    void detectaClaveIncorrecta() {
        byte[] c = AesGcm.cifrar(clave, new byte[]{1, 2, 3}, aad);
        assertThrows(SecurityException.class, () -> AesGcm.descifrar(AesGcm.nuevaClave(), c, aad));
    }
}
