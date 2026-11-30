package pe.uni.fiee.urna.crypto;

import java.security.SecureRandom;

/** Única fuente de aleatoriedad del sistema (nunca java.util.Random). */
public final class Aleatorio {
    private static final SecureRandom RNG = new SecureRandom();

    private Aleatorio() { }

    public static byte[] bytes(int n) {
        byte[] b = new byte[n];
        RNG.nextBytes(b);
        return b;
    }
}
