package pe.uni.fiee.urna.util;

import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.model.UsuarioSesion;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Sesión en MEMORIA (no se guarda en la BD a propósito: registrar horas de acceso
 * de votantes permitiría correlacionarlas con el orden del tablón).
 * Expira por inactividad y por tiempo absoluto.
 */
public final class Sesion {
    public static final Duration INACTIVIDAD = Duration.ofMinutes(10);
    public static final Duration ABSOLUTA = Duration.ofMinutes(30);

    private static UsuarioSesion usuario;
    private static Instant inicio;
    private static Instant ultimaActividad;

    private Sesion() { }

    public static synchronized void iniciar(UsuarioSesion u) {
        usuario = u;
        inicio = ultimaActividad = Instant.now();
    }

    /** Devuelve el usuario si la sesión sigue vigente (y renueva la inactividad). */
    public static synchronized Optional<UsuarioSesion> actual() {
        if (usuario == null) return Optional.empty();
        Instant ahora = Instant.now();
        if (Duration.between(ultimaActividad, ahora).compareTo(INACTIVIDAD) > 0
                || Duration.between(inicio, ahora).compareTo(ABSOLUTA) > 0) {
            cerrar();
            return Optional.empty();
        }
        ultimaActividad = ahora;
        return Optional.of(usuario);
    }

    public static synchronized boolean tieneRol(Rol rol) {
        return actual().map(u -> u.roles().contains(rol)).orElse(false);
    }

    /** Cerrar sesión borra el estado de verdad. */
    public static synchronized void cerrar() {
        usuario = null;
        inicio = ultimaActividad = null;
    }
}
