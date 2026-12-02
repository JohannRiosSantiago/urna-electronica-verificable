package pe.uni.fiee.urna.crypto;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Formato del archivo .uev que recibe cada custodio. La línea de datos es:
 *   UEV1:{eleccionId}:{k}:{x}:{y en hexadecimal}
 * Las líneas que empiezan con '#' son comentarios. La BD guarda solo el SHA-256 de la
 * línea de datos (urna.custodio.hash_fragmento) para validar el archivo en el escrutinio.
 */
public final class ArchivoFragmento {
    private static final Pattern LINEA = Pattern.compile("UEV1:(\\d+):(\\d+):(\\d+):([0-9a-f]+)");

    private ArchivoFragmento() { }

    public record Datos(int eleccionId, int k, Shamir.Fragmento fragmento) { }

    public static String lineaDatos(int eleccionId, int k, Shamir.Fragmento f) {
        return "UEV1:" + eleccionId + ":" + k + ":" + f.x() + ":" + f.y().toString(16);
    }

    public static String contenido(int eleccionId, String eleccion, int k, int n,
                                   String custodio, Shamir.Fragmento f) {
        return "# Urna Electrónica Verificable — fragmento de la clave privada\n"
             + "# Elección: " + eleccion.replace("\n", " ") + " (id " + eleccionId + ")\n"
             + "# Custodio: " + custodio + "\n"
             + "# Umbral: se necesitan " + k + " de " + n + " fragmentos para abrir la urna.\n"
             + "# Guarda este archivo en un USB personal. No lo compartas ni lo modifiques.\n"
             + lineaDatos(eleccionId, k, f) + "\n";
    }

    public static Datos leer(String contenido) {
        for (String linea : contenido.split("\\R")) {
            String l = linea.trim();
            if (l.isEmpty() || l.startsWith("#")) continue;
            Matcher m = LINEA.matcher(l);
            if (!m.matches()) break;
            return new Datos(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                    new Shamir.Fragmento(Integer.parseInt(m.group(3)), new BigInteger(m.group(4), 16)));
        }
        throw new IllegalArgumentException("El archivo no es un fragmento válido");
    }

    public static byte[] hash(String lineaDatos) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(lineaDatos.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
