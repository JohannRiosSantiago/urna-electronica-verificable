package pe.uni.fiee.urna.crypto;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/** Vectores oficiales del Apéndice B de la RFC 6238 (HMAC-SHA1, 8 dígitos). */
class TotpTest {
    private static final byte[] SECRETO = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    private static String rfc(long segundos) {
        return Totp.codigo(SECRETO, segundos / Totp.PASO_SEGUNDOS, 8);
    }

    @Test
    void vectoresRfc6238() {
        assertEquals("94287082", rfc(59L));
        assertEquals("07081804", rfc(1111111109L));
        assertEquals("14050471", rfc(1111111111L));
        assertEquals("89005924", rfc(1234567890L));
        assertEquals("69279037", rfc(2000000000L));
        assertEquals("65353130", rfc(20000000000L));
    }

    @Test
    void aceptaCodigoActualYVecinosPeroNoLejanos() {
        Instant t = Instant.ofEpochSecond(1_700_000_000L);
        long paso = Totp.pasoActual(t);
        assertTrue(Totp.verificar(SECRETO, Totp.codigo(SECRETO, paso, 6), t));
        assertTrue(Totp.verificar(SECRETO, Totp.codigo(SECRETO, paso - 1, 6), t));
        assertTrue(Totp.verificar(SECRETO, Totp.codigo(SECRETO, paso + 1, 6), t));
        assertFalse(Totp.verificar(SECRETO, Totp.codigo(SECRETO, paso - 3, 6), t));
    }

    @Test
    void rechazaFormatosInvalidos() {
        Instant t = Instant.now();
        assertFalse(Totp.verificar(SECRETO, null, t));
        assertFalse(Totp.verificar(SECRETO, "12345", t));
        assertFalse(Totp.verificar(SECRETO, "abcdef", t));
        assertFalse(Totp.verificar(SECRETO, "1234567", t));
    }

    @Test
    void base32IdaYVuelta() {
        byte[] s = Totp.nuevoSecreto();
        assertArrayEquals(s, Base32.decodificar(Base32.codificar(s)));
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", Base32.codificar(SECRETO));
    }
}
