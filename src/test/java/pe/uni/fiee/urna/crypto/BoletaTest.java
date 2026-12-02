package pe.uni.fiee.urna.crypto;

import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BoletaTest {
    private static final KeyPair PAR = Rsa.generar();

    @Test
    void cifrarYDescifrarConLaClavePrivada() {
        Boleta.Cifrada b = Boleta.cifrar(PAR.getPublic(), 7, 42, "DOCENTE");
        assertEquals(42, Boleta.descifrar(PAR.getPrivate(), 7, "DOCENTE", b));
        Boleta.Cifrada sinGrupo = Boleta.cifrar(PAR.getPublic(), 7, 5, null);
        assertEquals(5, Boleta.descifrar(PAR.getPrivate(), 7, null, sinGrupo));
    }

    @Test
    void mismoVotoProduceCifradosDistintos() {
        Boleta.Cifrada a = Boleta.cifrar(PAR.getPublic(), 7, 42, null);
        Boleta.Cifrada b = Boleta.cifrar(PAR.getPublic(), 7, 42, null);
        assertFalse(java.util.Arrays.equals(a.votoCifrado(), b.votoCifrado()));
    }

    @Test
    void detectaCambioDeGrupoEleccionOContenido() {
        Boleta.Cifrada b = Boleta.cifrar(PAR.getPublic(), 7, 42, "ESTUDIANTE");
        assertThrows(SecurityException.class, () -> Boleta.descifrar(PAR.getPrivate(), 7, "DOCENTE", b));
        assertThrows(SecurityException.class, () -> Boleta.descifrar(PAR.getPrivate(), 8, "ESTUDIANTE", b));
        b.votoCifrado()[0] ^= 1;
        assertThrows(SecurityException.class, () -> Boleta.descifrar(PAR.getPrivate(), 7, "ESTUDIANTE", b));
    }

    @Test
    void hashDeBloqueDependeDeTodosLosCampos() {
        byte[] iv = new byte[12], ct = new byte[41], kc = new byte[384];
        byte[] h = CadenaVotos.hashBloque(1, 1, "ABCDEFGHJKLM", iv, ct, kc, null, CadenaVotos.GENESIS);
        assertEquals(32, h.length);
        assertArrayEquals(h, CadenaVotos.hashBloque(1, 1, "ABCDEFGHJKLM", iv, ct, kc, null, CadenaVotos.GENESIS));
        assertFalse(java.util.Arrays.equals(h, CadenaVotos.hashBloque(1, 2, "ABCDEFGHJKLM", iv, ct, kc, null, CadenaVotos.GENESIS)));
        assertFalse(java.util.Arrays.equals(h, CadenaVotos.hashBloque(1, 1, "ABCDEFGHJKLM", iv, ct, kc, "DOCENTE", CadenaVotos.GENESIS)));
        ct[3] = 9;
        assertFalse(java.util.Arrays.equals(h, CadenaVotos.hashBloque(1, 1, "ABCDEFGHJKLM", iv, ct, kc, null, CadenaVotos.GENESIS)));
    }

    @Test
    void codigosDeSeguimiento() {
        Set<String> vistos = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String c = CadenaVotos.nuevoCodigo();
            assertTrue(c.matches("[A-HJ-NP-Z2-9]{12}"), c);
            assertTrue(vistos.add(c), "código repetido");
        }
        assertEquals("ABCDEFGHJKLM", CadenaVotos.normalizar(" abcd-efgh-jklm "));
        assertEquals("ABCD-EFGH-JKLM", CadenaVotos.legible("ABCDEFGHJKLM"));
    }
}
