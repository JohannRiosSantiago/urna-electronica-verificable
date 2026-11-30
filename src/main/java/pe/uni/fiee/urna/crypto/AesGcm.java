package pe.uni.fiee.urna.crypto;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;

/**
 * AES-256-GCM. Formato de salida: IV (12 bytes) || texto cifrado || tag (16 bytes).
 * El IV es aleatorio en CADA llamada: nunca se reutiliza con la misma clave.
 * "aad" (datos asociados) no se cifra pero queda autenticado: sirve para atar el
 * cifrado a un contexto (p. ej. el id de la cuenta).
 */
public final class AesGcm {
    public static final int BYTES_CLAVE = 32;
    public static final int BYTES_IV = 12;
    private static final int BITS_TAG = 128;

    private AesGcm() { }

    public static byte[] nuevaClave() {
        return Aleatorio.bytes(BYTES_CLAVE);
    }

    public static byte[] cifrar(byte[] clave, byte[] textoPlano, byte[] aad) {
        validarClave(clave);
        byte[] iv = Aleatorio.bytes(BYTES_IV);
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(clave, "AES"), new GCMParameterSpec(BITS_TAG, iv));
            if (aad != null) c.updateAAD(aad);
            byte[] ct = c.doFinal(textoPlano);
            return ByteBuffer.allocate(iv.length + ct.length).put(iv).put(ct).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Error al cifrar", e);
        }
    }

    /** Lanza SecurityException si el dato fue alterado o la clave/aad no coinciden. */
    public static byte[] descifrar(byte[] clave, byte[] datos, byte[] aad) {
        validarClave(clave);
        if (datos == null || datos.length < BYTES_IV + BITS_TAG / 8)
            throw new SecurityException("Dato cifrado inválido");
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(clave, "AES"),
                    new GCMParameterSpec(BITS_TAG, datos, 0, BYTES_IV));
            if (aad != null) c.updateAAD(aad);
            return c.doFinal(datos, BYTES_IV, datos.length - BYTES_IV);
        } catch (AEADBadTagException e) {
            throw new SecurityException("El dato cifrado fue alterado o la clave no coincide", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Error al descifrar", e);
        }
    }

    private static void validarClave(byte[] clave) {
        if (clave == null || clave.length != BYTES_CLAVE)
            throw new IllegalArgumentException("La clave AES debe tener 32 bytes");
    }
}
