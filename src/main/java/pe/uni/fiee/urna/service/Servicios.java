package pe.uni.fiee.urna.service;

/** Instancias compartidas por los controladores (una sola app de escritorio). */
public final class Servicios {
    public static final AuthService AUTH = new AuthService();
    public static final EleccionService ELECCIONES = new EleccionService();
    public static final VotoService VOTOS = new VotoService();

    private Servicios() { }
}
