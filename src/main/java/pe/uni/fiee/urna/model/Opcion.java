package pe.uni.fiee.urna.model;

/** Fila de urna.opcion. */
public record Opcion(int id, int eleccionId, int numero, String nombre, String descripcion, boolean votoBlanco) {
    @Override
    public String toString() { return votoBlanco ? nombre : numero + ". " + nombre; }
}
