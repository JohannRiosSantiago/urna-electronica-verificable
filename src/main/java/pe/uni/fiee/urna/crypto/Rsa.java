package pe.uni.fiee.urna.crypto;

import javax.crypto.Cipher;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

/**
 * RSA-3072 (nivel de seguridad de 128 bits) con relleno OAEP (SHA-256).
 * La clave pública "cierra" la urna (M3); la privada solo se usa en el escrutinio (M4).
 */
public final class Rsa {
    public static final int BITS = 3072;
    private static final String TRANSFORMACION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding";
    private static final OAEPParameterSpec OAEP = new OAEPParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);

    private Rsa() { }

    public static KeyPair generar() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(BITS);
            return g.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("RSA no disponible", e);
        }
    }

    public static PublicKey publicaDe(byte[] x509) {
        try {
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(x509));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Clave pública inválida", e);
        }
    }

    public static PrivateKey privadaDe(byte[] pkcs8) {
        try {
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Clave privada inválida", e);
        }
    }

    /** Envuelve (cifra) una clave simétrica corta con la clave pública. */
    public static byte[] envolver(PublicKey pub, byte[] datos) {
        try {
            Cipher c = Cipher.getInstance(TRANSFORMACION);
            c.init(Cipher.ENCRYPT_MODE, pub, OAEP);
            return c.doFinal(datos);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Error RSA-OAEP", e);
        }
    }

    public static byte[] desenvolver(PrivateKey priv, byte[] datos) {
        try {
            Cipher c = Cipher.getInstance(TRANSFORMACION);
            c.init(Cipher.DECRYPT_MODE, priv, OAEP);
            return c.doFinal(datos);
        } catch (GeneralSecurityException e) {
            throw new SecurityException("No se pudo descifrar con la clave privada", e);
        }
    }
}
