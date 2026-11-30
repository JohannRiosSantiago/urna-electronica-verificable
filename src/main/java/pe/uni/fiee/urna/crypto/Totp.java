package pe.uni.fiee.urna.crypto;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;

/**
 * TOTP según RFC 6238 (HMAC-SHA1, pasos de 30 s, 6 dígitos): compatible con
 * Google Authenticator, Microsoft Authenticator, etc.
 */
public final class Totp {
    public static final int PASO_SEGUNDOS = 30;
    public static final int DIGITOS = 6;
    /** Pasos aceptados antes y después del actual (tolerancia de reloj: ±30 s). */
    public static final int VENTANA = 1;

    private Totp() { }

    public static byte[] nuevoSecreto() {
        return Aleatorio.bytes(20); // 160 bits, lo que recomienda la RFC 4226
    }

    public static String codigo(byte[] secreto, long paso, int digitos) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secreto, "HmacSHA1"));
            byte[] h = mac.doFinal(ByteBuffer.allocate(8).putLong(paso).array());
            int offset = h[h.length - 1] & 0x0F;
            int binario = ((h[offset] & 0x7F) << 24) | ((h[offset + 1] & 0xFF) << 16)
                    | ((h[offset + 2] & 0xFF) << 8) | (h[offset + 3] & 0xFF);
            int modulo = (int) Math.pow(10, digitos);
            return String.format("%0" + digitos + "d", binario % modulo);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA1 no disponible", e);
        }
    }

    public static long pasoActual(Instant ahora) {
        return ahora.getEpochSecond() / PASO_SEGUNDOS;
    }

    public static boolean verificar(byte[] secreto, String ingresado, Instant ahora) {
        if (ingresado == null || !ingresado.matches("\\d{" + DIGITOS + "}")) return false;
        long paso = pasoActual(ahora);
        boolean ok = false;
        for (int d = -VENTANA; d <= VENTANA; d++) {   // sin salir antes: tiempo constante
            ok |= MessageDigest.isEqual(codigo(secreto, paso + d, DIGITOS).getBytes(), ingresado.getBytes());
        }
        return ok;
    }

    /** URI para registrar la cuenta en la app autenticadora (o generar un QR). */
    public static String uriOtpauth(String emisor, String cuenta, byte[] secreto) {
        String e = emisor.replace(" ", "%20");
        return "otpauth://totp/" + e + ":" + cuenta + "?secret=" + Base32.codificar(secreto)
                + "&issuer=" + e + "&algorithm=SHA1&digits=" + DIGITOS + "&period=" + PASO_SEGUNDOS;
    }
}
