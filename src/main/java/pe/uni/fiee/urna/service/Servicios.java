package pe.uni.fiee.urna.service;

/** Instancias compartidas por los controladores (una sola app de escritorio). */
public final class Servicios {
    public static final AuthService AUTH = new AuthService();

    private Servicios() { }
}
