package pe.uni.fiee.urna.crypto;

import org.junit.jupiter.api.Test;

import java.security.KeyPair;

import static org.junit.jupiter.api.Assertions.*;

class RsaTest {
    private static final KeyPair PAR = Rsa.generar();

    @Test
    void envolverYDesenvolverClaveAes() {
        byte[] k = AesGcm.nuevaClave();
        byte[] env = Rsa.envolver(PAR.getPublic(), k);
        assertEquals(Rsa.BITS / 8, env.length);
        assertArrayEquals(k, Rsa.desenvolver(PAR.getPrivate(), env));
    }

    @Test
    void codificacionDeClaves() {
        assertEquals(PAR.getPublic(), Rsa.publicaDe(PAR.getPublic().getEncoded()));
        assertEquals(PAR.getPrivate(), Rsa.privadaDe(PAR.getPrivate().getEncoded()));
        assertTrue(PAR.getPublic().getEncoded().length <= 1024, "cabe en urna.eleccion.clave_publica");
    }

    @Test
    void otraClavePrivadaNoDescifra() {
        byte[] env = Rsa.envolver(PAR.getPublic(), AesGcm.nuevaClave());
        assertThrows(SecurityException.class, () -> Rsa.desenvolver(Rsa.generar().getPrivate(), env));
    }
}
