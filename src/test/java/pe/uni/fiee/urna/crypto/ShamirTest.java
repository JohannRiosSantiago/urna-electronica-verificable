package pe.uni.fiee.urna.crypto;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShamirTest {

    @Test
    void cualquierCombinacionDeKFragmentosReconstruye() {
        byte[] secreto = AesGcm.nuevaClave();
        List<Shamir.Fragmento> f = Shamir.dividir(secreto, 2, 3);
        assertArrayEquals(secreto, Shamir.combinar(List.of(f.get(0), f.get(1)), 32));
        assertArrayEquals(secreto, Shamir.combinar(List.of(f.get(0), f.get(2)), 32));
        assertArrayEquals(secreto, Shamir.combinar(List.of(f.get(2), f.get(1)), 32));
        assertArrayEquals(secreto, Shamir.combinar(f, 32));
    }

    @Test
    void umbralTresDeCinco() {
        byte[] secreto = AesGcm.nuevaClave();
        List<Shamir.Fragmento> f = Shamir.dividir(secreto, 3, 5);
        assertArrayEquals(secreto, Shamir.combinar(List.of(f.get(4), f.get(1), f.get(3)), 32));
        // Con k-1 fragmentos el resultado no es el secreto
        assertFalse(java.util.Arrays.equals(secreto, Shamir.combinar(List.of(f.get(0), f.get(1)), 32)));
    }

    @Test
    void secretoConCerosAlInicio() {
        byte[] secreto = new byte[32];
        secreto[31] = 7;
        List<Shamir.Fragmento> f = Shamir.dividir(secreto, 2, 2);
        assertArrayEquals(secreto, Shamir.combinar(f, 32));
    }

    @Test
    void rechazaParametrosYFragmentosInvalidos() {
        byte[] s = AesGcm.nuevaClave();
        assertThrows(IllegalArgumentException.class, () -> Shamir.dividir(s, 1, 3));
        assertThrows(IllegalArgumentException.class, () -> Shamir.dividir(s, 4, 3));
        List<Shamir.Fragmento> f = Shamir.dividir(s, 2, 3);
        assertThrows(IllegalArgumentException.class, () -> Shamir.combinar(List.of(f.get(0), f.get(0)), 32));
    }

    @Test
    void archivoDeFragmentoIdaYVuelta() {
        List<Shamir.Fragmento> f = Shamir.dividir(AesGcm.nuevaClave(), 2, 3);
        String txt = ArchivoFragmento.contenido(7, "Elección de prueba", 2, 3, "20990002B LUIS PAREDES", f.get(1));
        ArchivoFragmento.Datos d = ArchivoFragmento.leer(txt);
        assertEquals(7, d.eleccionId());
        assertEquals(2, d.k());
        assertEquals(f.get(1), d.fragmento());
        assertThrows(IllegalArgumentException.class, () -> ArchivoFragmento.leer("# solo comentario\nbasura"));
    }
}
