package pe.uni.fiee.urna.service;

import org.junit.jupiter.api.Test;
import pe.uni.fiee.urna.crypto.AesGcm;
import pe.uni.fiee.urna.crypto.Boleta;
import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.crypto.Rsa;
import pe.uni.fiee.urna.crypto.Shamir;
import pe.uni.fiee.urna.model.FilaResultado;
import pe.uni.fiee.urna.model.Opcion;
import pe.uni.fiee.urna.model.TipoEleccion;

import java.security.KeyPair;
import java.security.PrivateKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Simulación completa del módulo M4 sin base de datos: claves → votos → cadena → escrutinio. */
class EscrutadorTest {
    private static final int ELECCION = 1003;
    private static final KeyPair PAR = Rsa.generar();
    private static final List<Opcion> OPCIONES = List.of(
            new Opcion(11, ELECCION, 2, "Lista 2", null, false),
            new Opcion(12, ELECCION, 6, "Lista 6", null, false),
            new Opcion(13, ELECCION, 99, "Voto en blanco", null, true));
    private static final Set<Integer> IDS = Set.of(11, 12, 13);

    /** Arma una cadena válida con los votos dados: {opcionId, grupo}. */
    private static List<CadenaVotos.Bloque> urna(Object[][] votos) {
        List<CadenaVotos.Bloque> out = new ArrayList<>();
        byte[] anterior = CadenaVotos.GENESIS;
        int sec = 1;
        for (Object[] v : votos) {
            String grupo = (String) v[1];
            Boleta.Cifrada b = Boleta.cifrar(PAR.getPublic(), ELECCION, (Integer) v[0], grupo);
            String codigo = CadenaVotos.nuevoCodigo();
            byte[] hash = CadenaVotos.hashBloque(ELECCION, sec, codigo, b.iv(), b.votoCifrado(), b.claveCifrada(), grupo, anterior);
            out.add(new CadenaVotos.Bloque(sec, codigo, b.iv(), b.votoCifrado(), b.claveCifrada(), grupo, anterior, hash));
            anterior = hash;
            sec++;
        }
        return out;
    }

    private static Object[][] votosPonderados() {
        String d = "DOCENTE", e = "ESTUDIANTE";
        return new Object[][]{
                {11, d}, {11, d}, {11, d}, {12, d}, {13, d},             // docentes: L2=3, L6=1, blanco=1
                {11, e}, {11, e}, {12, e}, {12, e}, {12, e}, {12, e}, {12, e}, {12, e}};  // estudiantes: L2=2, L6=6
    }

    @Test
    void reconstruyeLaClaveConDosDeTresFragmentos() {
        byte[] k = AesGcm.nuevaClave();
        byte[] privadaCifrada = AesGcm.cifrar(k, PAR.getPrivate().getEncoded(), EleccionService.aad(ELECCION));
        List<Shamir.Fragmento> f = Shamir.dividir(k, 2, 3);
        PrivateKey p = Escrutador.abrirClavePrivada(ELECCION, privadaCifrada, List.of(f.get(0), f.get(2)));
        assertArrayEquals(PAR.getPrivate().getEncoded(), p.getEncoded());

        // un fragmento solo no basta; un fragmento alterado tampoco; ni la clave de otra elección
        assertThrows(IllegalArgumentException.class,
                () -> Escrutador.abrirClavePrivada(ELECCION, privadaCifrada, List.of(f.get(1))));
        Shamir.Fragmento falso = new Shamir.Fragmento(2, f.get(1).y().add(java.math.BigInteger.ONE));
        assertThrows(SecurityException.class,
                () -> Escrutador.abrirClavePrivada(ELECCION, privadaCifrada, List.of(f.get(0), falso)));
        assertThrows(SecurityException.class,
                () -> Escrutador.abrirClavePrivada(ELECCION + 1, privadaCifrada, List.of(f.get(0), f.get(1))));
    }

    @Test
    void cuentaYPonderaSegunLey30220() {
        List<CadenaVotos.Bloque> bloques = urna(votosPonderados());
        assertTrue(CadenaVotos.primerBloqueInvalido(ELECCION, bloques).isEmpty());

        Escrutador.Conteo c = Escrutador.contar(PAR.getPrivate(), ELECCION, true, bloques, IDS);
        assertEquals(13, c.total());
        assertEquals(0, c.rechazados());
        assertEquals(3, c.docentes(11));
        assertEquals(6, c.estudiantes(12));

        List<FilaResultado> filas = Escrutador.calcular(OPCIONES, c, 2, 1);
        FilaResultado l2 = filas.get(0), l6 = filas.get(1), blanco = filas.get(2);
        assertEquals("Lista 2", l2.nombre());
        // L2 = (2·3/4 + 1·2/8)/3 = 58,33 %   L6 = (2·1/4 + 1·6/8)/3 = 41,67 %
        assertEquals(58.3333, l2.porcentaje(), 0.001);
        assertEquals(41.6667, l6.porcentaje(), 0.001);
        assertEquals(5, l2.votos());
        assertTrue(blanco.votoBlanco());
        assertNull(blanco.porcentaje());
        assertEquals(1, blanco.votos());
        // con más votos estudiantiles, la Lista 6 tiene más votos "brutos" pero pierde por la ponderación
        assertTrue(l6.votos() > l2.votos());

        String v = Escrutador.veredicto(TipoEleccion.RECTOR, filas, 12);
        assertTrue(v.startsWith("Gana 2. Lista 2"), v);
    }

    @Test
    void sinPonderarCuentaCadaVotoIgual() {
        List<CadenaVotos.Bloque> bloques = urna(new Object[][]{{11, null}, {12, null}, {12, null}, {13, null}});
        Escrutador.Conteo c = Escrutador.contar(PAR.getPrivate(), ELECCION, false, bloques, IDS);
        List<FilaResultado> filas = Escrutador.calcular(OPCIONES, c, null, null);
        assertEquals("Lista 6", filas.get(0).nombre());
        assertEquals(66.6667, filas.get(0).porcentaje(), 0.001);
        assertNull(filas.get(0).votosDocentes());
        assertTrue(Escrutador.veredicto(TipoEleccion.TERCIO_FACULTAD, filas, 3).startsWith("Lista más votada: 6. Lista 6"));
    }

    @Test
    void detectaBloquesAlteradosBorradosOReordenados() {
        List<CadenaVotos.Bloque> bloques = urna(votosPonderados());

        List<CadenaVotos.Bloque> alterada = new ArrayList<>(bloques);
        CadenaVotos.Bloque b = alterada.get(1);
        byte[] ct = b.votoCifrado().clone();
        ct[0] ^= 1;
        alterada.set(1, new CadenaVotos.Bloque(b.secuencia(), b.codigo(), b.iv(), ct, b.claveCifrada(), b.grupo(),
                b.hashAnterior(), b.hashBloque()));
        assertEquals(2, CadenaVotos.primerBloqueInvalido(ELECCION, alterada).getAsInt());

        List<CadenaVotos.Bloque> sinUno = new ArrayList<>(bloques);
        sinUno.remove(4);
        assertEquals(5, CadenaVotos.primerBloqueInvalido(ELECCION, sinUno).getAsInt());

        List<CadenaVotos.Bloque> cambioGrupo = new ArrayList<>(bloques);
        CadenaVotos.Bloque x = cambioGrupo.get(0);
        cambioGrupo.set(0, new CadenaVotos.Bloque(x.secuencia(), x.codigo(), x.iv(), x.votoCifrado(), x.claveCifrada(),
                "ESTUDIANTE", x.hashAnterior(), x.hashBloque()));
        assertEquals(1, CadenaVotos.primerBloqueInvalido(ELECCION, cambioGrupo).getAsInt());

        // de otra elección: los hashes incluyen el id de la elección
        assertTrue(CadenaVotos.primerBloqueInvalido(ELECCION + 1, bloques).isPresent());
    }

    @Test
    void rechazaBoletasDeGrupoIncorrectoAunqueLaCadenaSeaValida() {
        // Alguien con acceso de escritura rehace la cadena cambiando el grupo de un voto:
        // la cadena cuadra, pero el grupo está atado al cifrado (AAD) y la boleta se rechaza.
        Boleta.Cifrada b = Boleta.cifrar(PAR.getPublic(), ELECCION, 11, "DOCENTE");
        byte[] h = CadenaVotos.hashBloque(ELECCION, 1, "AAAABBBBCCCC", b.iv(), b.votoCifrado(), b.claveCifrada(),
                "ESTUDIANTE", CadenaVotos.GENESIS);
        List<CadenaVotos.Bloque> bloques = List.of(new CadenaVotos.Bloque(1, "AAAABBBBCCCC", b.iv(), b.votoCifrado(),
                b.claveCifrada(), "ESTUDIANTE", CadenaVotos.GENESIS, h));
        assertTrue(CadenaVotos.primerBloqueInvalido(ELECCION, bloques).isEmpty());
        Escrutador.Conteo c = Escrutador.contar(PAR.getPrivate(), ELECCION, true, bloques, IDS);
        assertEquals(1, c.rechazados());
        assertEquals(0, c.votos(11));

        // voto con grupo en una elección no ponderada, u opción inexistente: rechazados
        assertEquals(1, Escrutador.contar(PAR.getPrivate(), ELECCION, false, urna(new Object[][]{{11, "DOCENTE"}}), IDS).rechazados());
        assertEquals(1, Escrutador.contar(PAR.getPrivate(), ELECCION, false, urna(new Object[][]{{77, null}}), IDS).rechazados());
    }

    @Test
    void veredictos() {
        List<FilaResultado> segundaVuelta = List.of(
                new FilaResultado(1, 2, "Lista 2", false, 40, null, null, 45.0),
                new FilaResultado(2, 6, "Lista 6", false, 35, null, null, 40.0),
                new FilaResultado(3, 10, "Lista 10", false, 13, null, null, 15.0));
        assertTrue(Escrutador.veredicto(TipoEleccion.RECTOR, segundaVuelta, 88).contains("segunda vuelta entre 2. Lista 2 y 6. Lista 6"));

        List<FilaResultado> empate = List.of(
                new FilaResultado(1, 2, "Lista 2", false, 5, null, null, 50.0),
                new FilaResultado(2, 6, "Lista 6", false, 5, null, null, 50.0));
        assertTrue(Escrutador.veredicto(TipoEleccion.TERCIO_UNIVERSITARIO, empate, 10).startsWith("Empate"));

        assertTrue(Escrutador.veredicto(TipoEleccion.RECTOR, empate, 0).startsWith("No hubo votos válidos"));
    }
}
