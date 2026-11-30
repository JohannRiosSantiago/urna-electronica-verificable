package pe.uni.fiee.urna.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lee db.properties. Se busca primero en la carpeta de trabajo (raíz del proyecto
 * en IntelliJ) y luego en ~/.urna/db.properties. El archivo NO se sube a GitHub.
 */
public final class Config {
    private static final String ARCHIVO = "db.properties";
    private static Properties props;

    private Config() { }

    public static synchronized String get(String clave) {
        if (props == null) props = cargar();
        String v = props.getProperty(clave);
        if (v == null || v.isBlank())
            throw new IllegalStateException("Falta la propiedad '" + clave + "' en " + ARCHIVO);
        return v.trim();
    }

    private static Properties cargar() {
        Path[] candidatos = {
            Path.of(ARCHIVO),
            Path.of(System.getProperty("user.home"), ".urna", ARCHIVO)
        };
        for (Path p : candidatos) {
            if (Files.isRegularFile(p)) {
                Properties pr = new Properties();
                try (InputStream in = Files.newInputStream(p)) {
                    pr.load(in);
                    return pr;
                } catch (IOException e) {
                    throw new IllegalStateException("No se pudo leer " + p.toAbsolutePath(), e);
                }
            }
        }
        throw new IllegalStateException("No se encontró " + ARCHIVO
                + ". Copia db.properties.example como db.properties y complétalo.");
    }
}
