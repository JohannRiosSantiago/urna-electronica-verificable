package pe.uni.fiee.urna.service;

import org.junit.jupiter.api.Test;
import pe.uni.fiee.urna.crypto.Boleta;
import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.crypto.Rsa;
import pe.uni.fiee.urna.model.VerificacionCadena;

import java.security.KeyPair;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Auditoría del tablón público (módulo M5). */
class TablonServiceTest {
    private static final int E = 1;
    private static final KeyPair PAR = Rsa.generar();

    private static List<CadenaVotos.Bloque> cadena(int n) {
        List<CadenaVotos.Bloque> out = new ArrayList<>();
        byte[] ant = CadenaVotos.GENESIS;
        for (int s = 1; s <= n; s++) {
            Boleta.Cifrada b = Boleta.cifrar(PAR.getPublic(), E, 10, null);
            String c = CadenaVotos.nuevoCodigo();
            byte[] h = CadenaVotos.hashBloque(E, s, c, b.iv(), b.votoCifrado(), b.claveCifrada(), null, ant);
            out.add(new CadenaVotos.Bloque(s, c, b.iv(), b.votoCifrado(), b.claveCifrada(), null, ant, h));
            ant = h;
        }
        return out;
    }

    @Test
    void abiertaEIntegra() {
        VerificacionCadena v = TablonService.verificar(E, cadena(4), null, null);
        assertTrue(v.integra());
        assertNull(v.coincideConEscrutinio());
        assertEquals(4, v.totalBloques());
    }

    @Test
    void escrutadaCoincideConElUltimoBloqueContado() {
        List<CadenaVotos.Bloque> c = cadena(3);
        VerificacionCadena v = TablonService.verificar(E, c, 3, c.get(2).hashBloque());
        assertTrue(v.coincideConEscrutinio());
        assertTrue(v.integra());
    }

    @Test
    void detectaBloquesAgregadosDespuesDelEscrutinio() {
        List<CadenaVotos.Bloque> c = cadena(4);   // se escrutaron 3 y luego apareció un 4.º (cadena válida)
        VerificacionCadena v = TablonService.verificar(E, c, 3, c.get(2).hashBloque());
        assertNull(v.primerBloqueInvalido());
        assertFalse(v.coincideConEscrutinio());
        assertEquals(1, v.bloquesDespuesDelEscrutinio());
        assertFalse(v.integra());
    }

    @Test
    void detectaCadenaRehechaDistintaALaEscrutada() {
        List<CadenaVotos.Bloque> original = cadena(2);
        List<CadenaVotos.Bloque> rehecha = cadena(2);      // mismos 2 bloques en número, contenido distinto
        VerificacionCadena v = TablonService.verificar(E, rehecha, 2, original.get(1).hashBloque());
        assertNull(v.primerBloqueInvalido());          // la cadena "cuadra" por sí sola...
        assertFalse(v.coincideConEscrutinio());        // ...pero no es la que contaron los custodios
    }

    @Test
    void detectaBloqueAlterado() {
        List<CadenaVotos.Bloque> c = cadena(3);
        CadenaVotos.Bloque b = c.get(2);
        c.set(2, new CadenaVotos.Bloque(3, "ZZZZZZZZZZZZ", b.iv(), b.votoCifrado(), b.claveCifrada(), null,
                b.hashAnterior(), b.hashBloque()));
        VerificacionCadena v = TablonService.verificar(E, c, null, null);
        assertEquals(Integer.valueOf(3), v.primerBloqueInvalido());
        assertFalse(v.integra());
    }

    @Test
    void escrutadaSinVotos() {
        assertTrue(TablonService.verificar(E, List.of(), 0, null).integra());
    }
}
