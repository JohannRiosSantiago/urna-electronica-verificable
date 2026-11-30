package pe.uni.fiee.urna.crypto;

import org.junit.jupiter.api.Test;

import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    @Test
    void verificaElHashDeLaCuentaDePrueba() {
        // Cuenta 20990001A de 04_datos_prueba.sql, contraseña Prueba#2026
        HexFormat hx = HexFormat.of();
        byte[] sal = hx.parseHex("05CD422E0A0DFFE5614967E382876292");
        byte[] hash = hx.parseHex("BA85F0C429C3AAF04EA95CB980A6242C90F6DB1ACE4D4DD332185E68004D7DAD");
        assertTrue(PasswordHasher.verificar("Prueba#2026".toCharArray(), sal, 600_000, hash));
        assertFalse(PasswordHasher.verificar("prueba#2026".toCharArray(), sal, 600_000, hash));
    }

    @Test
    void mismaContrasenaDaHashesDistintosPorLaSal() {
        PasswordHasher.Hash a = PasswordHasher.generar("ClaveSegura123".toCharArray());
        PasswordHasher.Hash b = PasswordHasher.generar("ClaveSegura123".toCharArray());
        assertFalse(java.util.Arrays.equals(a.hash(), b.hash()));
        assertTrue(PasswordHasher.verificar("ClaveSegura123".toCharArray(), a.sal(), a.iteraciones(), a.hash()));
    }
}
