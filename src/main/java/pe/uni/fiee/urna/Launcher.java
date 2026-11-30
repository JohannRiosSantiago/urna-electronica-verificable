package pe.uni.fiee.urna;

/**
 * Punto de entrada del .jar. NO extiende Application: así el jar sombreado
 * (maven-shade) arranca JavaFX sin exigir el module-path.
 */
public final class Launcher {
    public static void main(String[] args) {
        App.main(args);
    }
}
