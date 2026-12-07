package pe.uni.fiee.urna.model;

import java.util.Set;
import java.util.stream.Collectors;

/** Cuenta registrada con sus roles (pantalla de roles y custodios). */
public record CuentaRoles(int cuentaId, String codigoUni, String nombre, String correo, boolean activa,
                          boolean totpActivo, Set<Rol> roles) {

    public boolean tiene(Rol r) { return roles.contains(r); }

    public String rolesTexto() {
        return roles.stream().sorted().map(Enum::name).collect(Collectors.joining(", "));
    }

    @Override
    public String toString() { return codigoUni + "  " + nombre + "   [" + rolesTexto() + "]"; }
}
