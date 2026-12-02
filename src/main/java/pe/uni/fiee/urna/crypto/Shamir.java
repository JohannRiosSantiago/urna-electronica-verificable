package pe.uni.fiee.urna.crypto;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Esquema de umbral de Shamir (1979) sobre el cuerpo primo GF(p), p = 2^521 - 1
 * (primo de Mersenne, mayor que cualquier secreto de 256 bits).
 *
 * El secreto es el término independiente de un polinomio aleatorio de grado k-1:
 *   f(x) = s + a1·x + ... + a(k-1)·x^(k-1)  (mod p)
 * Cada custodio recibe un punto (x, f(x)). Con k puntos se reconstruye s por
 * interpolación de Lagrange en x = 0; con k-1 puntos no se obtiene información de s.
 *
 * Nota de seguridad (Semana 12, "no escribas tu propia criptografía"): la JCA no trae
 * Shamir. Esta implementación es la versión de libro, usa SecureRandom y se valida con
 * pruebas JUnit (ShamirTest).
 */
public final class Shamir {
    public static final BigInteger PRIMO = BigInteger.ONE.shiftLeft(521).subtract(BigInteger.ONE);
    private static final SecureRandom RNG = new SecureRandom();

    private Shamir() { }

    public record Fragmento(int x, BigInteger y) { }

    public static List<Fragmento> dividir(byte[] secreto, int k, int n) {
        if (k < 2 || k > n || n > 255) throw new IllegalArgumentException("Se requiere 2 <= k <= n <= 255");
        BigInteger s = new BigInteger(1, secreto);
        if (s.compareTo(PRIMO) >= 0) throw new IllegalArgumentException("Secreto demasiado grande");

        BigInteger[] coef = new BigInteger[k];
        coef[0] = s;
        for (int i = 1; i < k; i++) coef[i] = aleatorioModP();

        List<Fragmento> out = new ArrayList<>(n);
        for (int x = 1; x <= n; x++) {
            BigInteger bx = BigInteger.valueOf(x), y = BigInteger.ZERO;
            for (int i = k - 1; i >= 0; i--) y = y.multiply(bx).add(coef[i]).mod(PRIMO);   // Horner
            out.add(new Fragmento(x, y));
        }
        return out;
    }

    /** Reconstruye el secreto (longitud fija en bytes) a partir de al menos k fragmentos. */
    public static byte[] combinar(List<Fragmento> frags, int bytesSecreto) {
        if (frags == null || frags.size() < 2) throw new IllegalArgumentException("Se necesitan al menos 2 fragmentos");
        Set<Integer> xs = new HashSet<>();
        for (Fragmento f : frags) {
            if (f.x() < 1 || !xs.add(f.x())) throw new IllegalArgumentException("Fragmentos repetidos o inválidos");
        }
        BigInteger s = BigInteger.ZERO;
        for (Fragmento fi : frags) {
            BigInteger num = BigInteger.ONE, den = BigInteger.ONE, xi = BigInteger.valueOf(fi.x());
            for (Fragmento fj : frags) {
                if (fj == fi) continue;
                BigInteger xj = BigInteger.valueOf(fj.x());
                num = num.multiply(xj.negate()).mod(PRIMO);       // (0 - xj)
                den = den.multiply(xi.subtract(xj)).mod(PRIMO);   // (xi - xj)
            }
            BigInteger li = num.multiply(den.modInverse(PRIMO)).mod(PRIMO);
            s = s.add(fi.y().multiply(li)).mod(PRIMO);
        }
        return aBytes(s, bytesSecreto);
    }

    private static BigInteger aleatorioModP() {
        BigInteger r;
        do { r = new BigInteger(PRIMO.bitLength(), RNG); } while (r.compareTo(PRIMO) >= 0);
        return r;
    }

    /** Pasa el número a exactamente n bytes (si no cabe, el resultado es basura y lo detecta AES-GCM). */
    private static byte[] aBytes(BigInteger v, int n) {
        byte[] raw = v.toByteArray(), out = new byte[n];
        int copiar = Math.min(raw.length, n);
        System.arraycopy(raw, raw.length - copiar, out, n - copiar, copiar);
        return out;
    }
}
