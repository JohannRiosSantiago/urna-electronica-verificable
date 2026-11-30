package pe.uni.fiee.urna.model;

import java.util.Set;

/** Lo que la app recuerda del usuario autenticado (solo en memoria). */
public record UsuarioSesion(int cuentaId, Persona persona, Set<Rol> roles) {
}
