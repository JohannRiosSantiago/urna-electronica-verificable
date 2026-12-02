package pe.uni.fiee.urna.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Arrays;

/**
 * Cifrado híbrido de una boleta (módulo M3):
 * - Contenido: versión (1 byte) || eleccionId (4) || opcionId (4) || relleno aleatorio (16).
 *   El relleno hace que dos votos por la misma lista den textos cifrados distintos.
 * - Se cifra con AES-256-GCM usando una clave K_v nueva para cada voto.
 * - K_v se envuelve con la clave pública RSA-OAEP de la elección.
 * - Datos asociados (AAD): eleccionId y grupo de voto. No se cifran, pero si alguien
 *   cambia el grupo o mueve el voto a otra elección, el descifrado falla.
 * Solo la clave privada (reconstruida por k custodios en M4) puede abrir la boleta.
 */
public final class Boleta {
    private static final byte VERSION = 1;
    private static final int RELLENO = 16;

    private Boleta() { }

    /** Boleta lista para el tablón: iv y texto cifrado por separado, más la clave envuelta. */
    public record Cifrada(byte[] iv, byte[] votoCifrado, byte[] claveCifrada) { }

    public static Cifrada cifrar(PublicKey publica, int eleccionId, int opcionId, String grupo) {
        byte[] claro = ByteBuffer.allocate(1 + 4 + 4 + RELLENO)
                .put(VERSION).putInt(eleccionId).putInt(opcionId).put(Aleatorio.bytes(RELLENO)).array();
        byte[] kv = AesGcm.nuevaClave();
        try {
            byte[] todo = AesGcm.cifrar(kv, claro, aad(eleccionId, grupo));        // IV || ct || tag
            byte[] iv = Arrays.copyOfRange(todo, 0, AesGcm.BYTES_IV);
            byte[] ct = Arrays.copyOfRange(todo, AesGcm.BYTES_IV, todo.length);
            return new Cifrada(iv, ct, Rsa.envolver(publica, kv));
        } finally {
            Arrays.fill(kv, (byte) 0);
            Arrays.fill(claro, (byte) 0);
        }
    }

    /** @return opcionId elegido. Lanza SecurityException si la boleta fue alterada. */
    public static int descifrar(PrivateKey privada, int eleccionId, String grupo, Cifrada b) {
        byte[] kv = Rsa.desenvolver(privada, b.claveCifrada());
        try {
            byte[] todo = ByteBuffer.allocate(b.iv().length + b.votoCifrado().length)
                    .put(b.iv()).put(b.votoCifrado()).array();
            ByteBuffer claro = ByteBuffer.wrap(AesGcm.descifrar(kv, todo, aad(eleccionId, grupo)));
            if (claro.get() != VERSION || claro.getInt() != eleccionId)
                throw new SecurityException("La boleta no corresponde a esta elección");
            return claro.getInt();
        } finally {
            Arrays.fill(kv, (byte) 0);
        }
    }

    private static byte[] aad(int eleccionId, String grupo) {
        byte[] g = (grupo == null ? "" : grupo).getBytes(StandardCharsets.US_ASCII);
        return ByteBuffer.allocate(4 + g.length).putInt(eleccionId).put(g).array();
    }
}
