package pe.uni.fiee.urna.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Fila de urna.eleccion con datos calculados para la vista. */
public record Eleccion(int id, String nombre, String descripcion, LocalDateTime inicio, LocalDateTime fin,
                       EstadoEleccion estado, int k, int n, boolean tieneClaves, int empadronados,
                       TipoEleccion tipo, String facultadSigla, Integer pesoDocentes, Integer pesoEstudiantes,
                       int empadronadosDocentes) {

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public String periodo() { return F.format(inicio) + " – " + F.format(fin); }

    public boolean ponderada() { return pesoDocentes != null; }

    public String ambito() { return facultadSigla == null ? "Toda la UNI" : "Facultad " + facultadSigla; }

    public String ponderacion() {
        if (!ponderada()) return "Voto no ponderado (cada voto vale igual)";
        int total = pesoDocentes + pesoEstudiantes;
        return "Ponderado: docentes " + pesoDocentes + "/" + total + ", estudiantes " + pesoEstudiantes + "/" + total;
    }

    /** Texto que muestra el ListView. */
    @Override
    public String toString() { return "#" + id + "  " + nombre + "  [" + estado + "]"; }
}
