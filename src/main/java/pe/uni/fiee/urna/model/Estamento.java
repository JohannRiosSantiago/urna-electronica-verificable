package pe.uni.fiee.urna.model;

/** Grupos del padrón que pueden habilitarse para votar en una elección. */
public enum Estamento {
    DOCENTE("padron.docente"),
    PREGRADO("padron.estudiante_pregrado"),
    POSGRADO("padron.estudiante_posgrado");

    private final String tabla;

    Estamento(String tabla) { this.tabla = tabla; }

    /** Nombre fijo de la tabla (nunca viene del usuario, así que es seguro en el SQL). */
    public String tabla() { return tabla; }
}
