package pe.uni.fiee.urna.service;

import pe.uni.fiee.urna.crypto.AesGcm;
import pe.uni.fiee.urna.crypto.Boleta;
import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.crypto.Rsa;
import pe.uni.fiee.urna.crypto.Shamir;
import pe.uni.fiee.urna.model.FilaResultado;
import pe.uni.fiee.urna.model.GrupoVoto;
import pe.uni.fiee.urna.model.Opcion;
import pe.uni.fiee.urna.model.TipoEleccion;

import java.security.PrivateKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lógica pura del escrutinio (módulo M4), sin base de datos ni pantallas, para poder
 * probarla con JUnit:
 * 1. reconstruir la clave privada con k fragmentos de Shamir;
 * 2. descifrar y contar cada boleta del tablón;
 * 3. calcular porcentajes (ponderados según la Ley 30220 si corresponde) y el veredicto.
 */
public final class Escrutador {

    private Escrutador() { }

    // ------------------------------------------------------------ 1. clave privada
    /**
     * Junta los fragmentos (Lagrange en x = 0) para obtener K y descifra con ella la clave
     * privada. Si los fragmentos no son de esta elección o no alcanzan, AES-GCM falla.
     * K y la clave en bytes se borran de memoria al terminar.
     */
    public static PrivateKey abrirClavePrivada(int eleccionId, byte[] privadaCifrada, List<Shamir.Fragmento> frags) {
        byte[] k = Shamir.combinar(frags, AesGcm.BYTES_CLAVE);
        byte[] pkcs8 = null;
        try {
            pkcs8 = AesGcm.descifrar(k, privadaCifrada, EleccionService.aad(eleccionId));
            return Rsa.privadaDe(pkcs8);
        } finally {
            Arrays.fill(k, (byte) 0);
            if (pkcs8 != null) Arrays.fill(pkcs8, (byte) 0);
        }
    }

    // ---------------------------------------------------------------- 2. conteo
    /** Votos por opción separados por grupo; "sinGrupo" se usa en las elecciones no ponderadas. */
    public static final class Conteo {
        final Map<Integer, int[]> porOpcion = new HashMap<>();   // opcionId -> {docentes, estudiantes, sinGrupo}
        int rechazados;
        int total;

        public int votos(int opcionId) {
            int[] v = porOpcion.get(opcionId);
            return v == null ? 0 : v[0] + v[1] + v[2];
        }
        public int docentes(int opcionId) { int[] v = porOpcion.get(opcionId); return v == null ? 0 : v[0]; }
        public int estudiantes(int opcionId) { int[] v = porOpcion.get(opcionId); return v == null ? 0 : v[1]; }
        public int rechazados() { return rechazados; }
        public int total() { return total; }
    }

    /**
     * Descifra cada boleta. Una boleta se rechaza (y no se cuenta) si no se puede descifrar,
     * si su grupo no corresponde al tipo de elección o si elige una opción que no existe.
     * La cadena de hashes se verifica ANTES de llamar a este método.
     */
    public static Conteo contar(PrivateKey privada, int eleccionId, boolean ponderada,
                                List<CadenaVotos.Bloque> bloques, Set<Integer> opcionesValidas) {
        Conteo c = new Conteo();
        for (CadenaVotos.Bloque b : bloques) {
            c.total++;
            int columna = columna(ponderada, b.grupo());
            if (columna < 0) { c.rechazados++; continue; }
            int opcion;
            try {
                opcion = Boleta.descifrar(privada, eleccionId, b.grupo(),
                        new Boleta.Cifrada(b.iv(), b.votoCifrado(), b.claveCifrada()));
            } catch (SecurityException | IllegalArgumentException e) {
                c.rechazados++;
                continue;
            }
            if (!opcionesValidas.contains(opcion)) { c.rechazados++; continue; }
            c.porOpcion.computeIfAbsent(opcion, x -> new int[3])[columna]++;
        }
        return c;
    }

    private static int columna(boolean ponderada, String grupo) {
        if (!ponderada) return grupo == null ? 2 : -1;
        if (GrupoVoto.DOCENTE.name().equals(grupo)) return 0;
        if (GrupoVoto.ESTUDIANTE.name().equals(grupo)) return 1;
        return -1;
    }

    // ----------------------------------------------------------- 3. resultados
    /**
     * Porcentajes sobre los votos válidos (sin blancos ni rechazados).
     * Ponderada (Ley 30220): % = (pD·%docentes + pE·%estudiantes) / (pD + pE).
     * Si un estamento no tiene votos válidos, se usa solo el otro.
     */
    public static List<FilaResultado> calcular(List<Opcion> opciones, Conteo c, Integer pesoDocentes,
                                               Integer pesoEstudiantes) {
        boolean ponderada = pesoDocentes != null;
        int validosDoc = 0, validosEst = 0, validos = 0;
        for (Opcion o : opciones) {
            if (o.votoBlanco()) continue;
            validosDoc += c.docentes(o.id());
            validosEst += c.estudiantes(o.id());
            validos += c.votos(o.id());
        }
        List<FilaResultado> filas = new ArrayList<>();
        for (Opcion o : opciones) {
            int votos = c.votos(o.id());
            Integer d = ponderada ? c.docentes(o.id()) : null;
            Integer e = ponderada ? c.estudiantes(o.id()) : null;
            Double pct = null;
            if (!o.votoBlanco()) {
                if (!ponderada) {
                    pct = validos == 0 ? 0.0 : 100.0 * votos / validos;
                } else {
                    double suma = 0, pesos = 0;
                    if (validosDoc > 0) { suma += pesoDocentes * (double) d / validosDoc; pesos += pesoDocentes; }
                    if (validosEst > 0) { suma += pesoEstudiantes * (double) e / validosEst; pesos += pesoEstudiantes; }
                    pct = pesos == 0 ? 0.0 : 100.0 * suma / pesos;
                }
            }
            filas.add(new FilaResultado(o.id(), o.numero(), o.nombre(), o.votoBlanco(), votos, d, e, pct));
        }
        // primero las listas de mayor a menor; el voto en blanco al final
        filas.sort(Comparator.comparing(FilaResultado::votoBlanco)
                .thenComparing(f -> f.porcentaje() == null ? 0 : f.porcentaje(), Comparator.reverseOrder())
                .thenComparingInt(FilaResultado::numero));
        return filas;
    }

    /** Texto con el resultado según el tipo de elección. */
    public static String veredicto(TipoEleccion tipo, List<FilaResultado> filas, int votosValidos) {
        List<FilaResultado> listas = filas.stream().filter(f -> !f.votoBlanco()).toList();
        if (votosValidos == 0 || listas.isEmpty()) return "No hubo votos válidos: no hay ganador.";
        FilaResultado primera = listas.get(0);
        List<FilaResultado> empatadas = listas.stream()
                .filter(f -> Math.abs(f.porcentaje() - primera.porcentaje()) < 1e-9).toList();
        if (empatadas.size() > 1) {
            return "Empate entre " + empatadas.stream().map(FilaResultado::opcionTexto)
                    .collect(Collectors.joining(", ")) + " (" + primera.porcentajeTexto() + " cada una).";
        }
        boolean mayoriaAbsoluta = tipo == TipoEleccion.RECTOR || tipo == TipoEleccion.DECANO;
        if (!mayoriaAbsoluta) {
            return "Lista más votada: " + primera.opcionTexto() + " con " + primera.porcentajeTexto()
                    + " de los votos válidos.";
        }
        if (primera.porcentaje() > 50.0) {
            return "Gana " + primera.opcionTexto() + " con " + primera.porcentajeTexto()
                    + " de los votos válidos (más de la mitad, Ley 30220).";
        }
        String segunda = listas.size() > 1 ? " y " + listas.get(1).opcionTexto() : "";
        return String.format(Locale.ROOT, "Ninguna lista supera el 50 %% de los votos válidos (la primera tiene %s): "
                + "correspondería una segunda vuelta entre %s%s.", primera.porcentajeTexto(), primera.opcionTexto(), segunda);
    }
}
