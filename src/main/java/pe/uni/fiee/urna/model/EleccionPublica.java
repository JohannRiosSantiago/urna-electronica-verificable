package pe.uni.fiee.urna.model;

/** Elección tal como la ve cualquiera en el tablón público (vista urna.v_eleccion_publica). */
public record EleccionPublica(int id, String nombre, EstadoEleccion estado, TipoEleccion tipo, String facultadSigla,
                              boolean ponderada, int totalBloques, Integer votosEscrutados, byte[] hashEscrutado) {
    @Override
    public String toString() { return "#" + id + "  " + nombre + "  [" + estado + "]"; }
}
