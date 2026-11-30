package pe.uni.fiee.urna.crypto;

import java.util.Base64;

/**
 * Utilidad: imprime una clave AES-256 nueva en Base64 para la propiedad
 * totp.clave de db.properties. Ejecutar UNA vez por instalación.
 */
public final class GenerarClave {
    public static void main(String[] args) {
        System.out.println(Base64.getEncoder().encodeToString(AesGcm.nuevaClave()));
    }
}
