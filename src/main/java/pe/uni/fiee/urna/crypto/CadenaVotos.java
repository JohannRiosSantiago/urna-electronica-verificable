package pe.uni.fiee.urna.crypto;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

/**
 * Hash de cada bloque del tablón público (urna.tablon). Cada bloque incluye el hash
 * del anterior: si alguien modifica o borra un voto, todos los hashes siguientes dejan
 * de coincidir (lo verifica el módulo M5).
 *
 * hash_bloque = SHA-256( "UEV-BLOQUE-1" || eleccionId || secuencia || codigo || iv ||
 *                        voto_cifrado || clave_cifrada || grupo || hash_anterior )
 * Cada campo de longitud variable va precedido de su longitud (4 bytes), para que
 * no haya dos combinaciones distintas que produzcan los mismos bytes.
 */
public final class CadenaVotos {
    public static final byte[] GENESIS = new byte[32];   // hash_anterior del primer bloque
    private static final String DOMINIO = "UEV-BLOQUE-1";
    private static final char[] B32 = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray(); // sin I, O, 0, 1

    private CadenaVotos() { }

    public static byte[] hashBloque(int eleccionId, int secuencia, String codigo, byte[] iv, byte[] votoCifrado,
                                    byte[] claveCifrada, String grupo, byte[] hashAnterior) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bos);
            campo(out, DOMINIO.getBytes(StandardCharsets.US_ASCII));
            out.writeInt(eleccionId);
            out.writeInt(secuencia);
            campo(out, codigo.getBytes(StandardCharsets.US_ASCII));
            campo(out, iv);
            campo(out, votoCifrado);
            campo(out, claveCifrada);
            campo(out, (grupo == null ? "" : grupo).getBytes(StandardCharsets.US_ASCII));
            campo(out, hashAnterior);
            return MessageDigest.getInstance("SHA-256").digest(bos.toByteArray());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Un bloque del tablón tal como está guardado en urna.tablon. */
    public record Bloque(int secuencia, String codigo, byte[] iv, byte[] votoCifrado, byte[] claveCifrada,
                         String grupo, byte[] hashAnterior, byte[] hashBloque) { }

    /**
     * Recorre la cadena de una elección (ordenada por secuencia) y comprueba que:
     * las secuencias van 1, 2, 3…; cada bloque apunta al hash del anterior (el primero, a GENESIS);
     * y el hash guardado coincide con el que se recalcula a partir del contenido.
     * @return la secuencia del primer bloque que falla, o vacío si toda la cadena es válida.
     */
    public static OptionalInt primerBloqueInvalido(int eleccionId, List<Bloque> bloques) {
        byte[] esperado = GENESIS;
        int secuencia = 1;
        for (Bloque b : bloques) {
            if (b.secuencia() != secuencia || !Arrays.equals(b.hashAnterior(), esperado)) return OptionalInt.of(secuencia);
            byte[] calculado = hashBloque(eleccionId, b.secuencia(), b.codigo(), b.iv(), b.votoCifrado(),
                    b.claveCifrada(), b.grupo(), b.hashAnterior());
            if (!MessageDigest.isEqual(calculado, b.hashBloque())) return OptionalInt.of(secuencia);
            esperado = b.hashBloque();
            secuencia++;
        }
        return OptionalInt.empty();
    }

    private static void campo(DataOutputStream out, byte[] b) throws IOException {
        out.writeInt(b.length);
        out.write(b);
    }

    /** Código de seguimiento de 12 caracteres (60 bits aleatorios), sin letras confusas. */
    public static String nuevoCodigo() {
        byte[] r = Aleatorio.bytes(8);
        long v = 0;
        for (byte b : r) v = (v << 8) | (b & 0xFF);
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(B32[(int) (v & 31)]);
            v >>>= 5;
        }
        return sb.toString();
    }

    /** "ABCD-EFGH-JKLM" para mostrarlo al votante. */
    public static String legible(String codigo) {
        return codigo.substring(0, 4) + "-" + codigo.substring(4, 8) + "-" + codigo.substring(8);
    }

    /** Acepta el código con o sin guiones/espacios y en minúsculas. */
    public static String normalizar(String codigo) {
        return codigo == null ? "" : codigo.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    public static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
