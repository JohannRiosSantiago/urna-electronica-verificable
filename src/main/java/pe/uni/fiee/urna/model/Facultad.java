package pe.uni.fiee.urna.model;

/** Fila de padron.facultad. */
public record Facultad(int id, String sigla, String nombre) {
    @Override
    public String toString() { return sigla + " — " + nombre; }
}
