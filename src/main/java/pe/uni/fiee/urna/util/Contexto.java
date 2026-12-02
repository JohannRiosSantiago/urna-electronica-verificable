package pe.uni.fiee.urna.util;

import pe.uni.fiee.urna.model.Comprobante;

/** Datos que se pasan entre pantallas. */
public final class Contexto {
    private static Integer eleccionSeleccionada;
    private static Integer eleccionAVotar;
    private static Comprobante comprobante;

    private Contexto() { }

    public static void seleccionarEleccion(Integer id) { eleccionSeleccionada = id; }

    /** Devuelve la elección marcada (pantalla de administración) y la limpia. */
    public static Integer tomarEleccionSeleccionada() {
        Integer id = eleccionSeleccionada;
        eleccionSeleccionada = null;
        return id;
    }

    public static void setEleccionAVotar(Integer id) { eleccionAVotar = id; }

    public static Integer getEleccionAVotar() { return eleccionAVotar; }

    public static void setComprobante(Comprobante c) { comprobante = c; }

    /** El comprobante se muestra una sola vez. */
    public static Comprobante tomarComprobante() {
        Comprobante c = comprobante;
        comprobante = null;
        return c;
    }
}
