package pe.uni.fiee.urna.util;

/** Datos que se pasan entre pantallas (por ejemplo, qué elección mostrar al volver). */
public final class Contexto {
    private static Integer eleccionSeleccionada;

    private Contexto() { }

    public static void seleccionarEleccion(Integer id) { eleccionSeleccionada = id; }

    /** Devuelve la elección marcada y la limpia. */
    public static Integer tomarEleccionSeleccionada() {
        Integer id = eleccionSeleccionada;
        eleccionSeleccionada = null;
        return id;
    }
}
