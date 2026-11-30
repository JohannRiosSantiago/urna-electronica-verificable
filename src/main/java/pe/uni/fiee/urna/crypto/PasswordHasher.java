package pe.uni.fiee.urna.crypto;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Contraseñas con PBKDF2-HMAC-SHA256 + sal aleatoria (OWASP). Nunca SHA-256 directo.
 * Compatible con los hashes de 04_datos_prueba.sql.
 */
public final class PasswordHasher {
    public static final int ITERACIONES = 600_000;
    public static final int BYTES_SAL = 16;
    public static final int BYTES_HASH = 32;

    private PasswordHasher() { }

    public record Hash(byte[] hash, byte[] sal, int iteraciones) { }

    public static Hash generar(char[] password) {
        byte[] sal = Aleatorio.bytes(BYTES_SAL);
        return new Hash(derivar(password, sal, ITERACIONES), sal, ITERACIONES);
    }

    public static boolean verificar(char[] password, byte[] sal, int iteraciones, byte[] esperado) {
        byte[] calculado = derivar(password, sal, iteraciones);
        return MessageDigest.isEqual(calculado, esperado); // comparación en tiempo constante
    }

    static byte[] derivar(char[] password, byte[] sal, int iteraciones) {
        PBEKeySpec spec = new PBEKeySpec(password, sal, iteraciones, BYTES_HASH * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 no disponible", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** Borra la contraseña de memoria apenas se usa. */
    public static void limpiar(char[] password) {
        if (password != null) Arrays.fill(password, '\0');
    }
}
