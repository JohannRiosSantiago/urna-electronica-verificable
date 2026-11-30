package pe.uni.fiee.urna.model;

/** Coincide con padron.rol (rol_id). */
public enum Rol {
    VOTANTE(1), ADMINISTRADOR(2), CUSTODIO(3);

    private final int id;

    Rol(int id) { this.id = id; }

    public int id() { return id; }

    public static Rol deId(int id) {
        for (Rol r : values()) if (r.id == id) return r;
        throw new IllegalArgumentException("Rol desconocido: " + id);
    }
}
