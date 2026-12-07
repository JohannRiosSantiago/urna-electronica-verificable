package pe.uni.fiee.urna.dao;

import pe.uni.fiee.urna.model.CuentaRoles;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.util.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Asignación de roles (padron.cuenta_rol). Las reglas que protegen al sistema se
 * comprueban DENTRO de la sentencia DELETE, para que dos administradores actuando a la
 * vez no puedan saltárselas.
 */
public class RolDAO {

    private static final String SQL_CUENTA = """
            SELECT c.cuenta_id, p.codigo_uni, p.nombres + N' ' + p.apellido_paterno
                       + COALESCE(N' ' + p.apellido_materno, N''),
                   p.correo, c.activa, c.totp_activo, cr.rol_id
            FROM padron.cuenta c
            JOIN padron.persona p ON p.persona_id = c.persona_id
            LEFT JOIN padron.cuenta_rol cr ON cr.cuenta_id = c.cuenta_id""";

    /** Cuenta registrada con ese código UNI (vacío si la persona aún no se registró). */
    public Optional<CuentaRoles> buscar(String codigoUni) throws SQLException {
        List<CuentaRoles> l = consultar(SQL_CUENTA + " WHERE p.codigo_uni = ?", codigoUni);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    /** Todas las cuentas que tienen el rol ADMINISTRADOR o CUSTODIO. */
    public List<CuentaRoles> conRolesEspeciales() throws SQLException {
        return consultar(SQL_CON_ROLES, null);
    }

    // El espacio inicial es necesario: SQL_CUENTA termina sin salto de línea.
    static final String SQL_CON_ROLES = SQL_CUENTA
            + " WHERE c.cuenta_id IN (SELECT cuenta_id FROM padron.cuenta_rol WHERE rol_id IN (2, 3))"
            + " ORDER BY p.codigo_uni";

    private List<CuentaRoles> consultar(String sql, String parametro) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            if (parametro != null) ps.setString(1, parametro);
            try (ResultSet rs = ps.executeQuery()) {
                Map<Integer, CuentaRoles> cuentas = new LinkedHashMap<>();
                Map<Integer, Set<Rol>> roles = new LinkedHashMap<>();
                while (rs.next()) {
                    int id = rs.getInt(1);
                    if (!cuentas.containsKey(id)) {
                        cuentas.put(id, new CuentaRoles(id, rs.getString(2).trim(), rs.getString(3), rs.getString(4),
                                rs.getBoolean(5), rs.getBoolean(6), Set.of()));
                        roles.put(id, EnumSet.noneOf(Rol.class));
                    }
                    int rol = rs.getInt(7);
                    if (!rs.wasNull()) roles.get(id).add(Rol.deId(rol));
                }
                List<CuentaRoles> out = new ArrayList<>();
                for (CuentaRoles c : cuentas.values()) {
                    out.add(new CuentaRoles(c.cuentaId(), c.codigoUni(), c.nombre(), c.correo(), c.activa(),
                            c.totpActivo(), Set.copyOf(roles.get(c.cuentaId()))));
                }
                return out;
            }
        }
    }

    /** Elecciones aún no escrutadas en las que la cuenta tiene un fragmento de la clave. */
    public int fragmentosPendientes(int cuentaId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT COUNT(*) FROM urna.custodio c
                     JOIN urna.eleccion e ON e.eleccion_id = c.eleccion_id
                     WHERE c.cuenta_id = ? AND e.estado <> 'ESCRUTADA'""")) {
            ps.setInt(1, cuentaId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** @return true si se agregó (false si ya lo tenía). */
    public boolean asignar(int cuentaId, Rol rol) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     INSERT INTO padron.cuenta_rol (cuenta_id, rol_id)
                     SELECT ?, ? WHERE NOT EXISTS
                         (SELECT 1 FROM padron.cuenta_rol WHERE cuenta_id = ? AND rol_id = ?)""")) {
            ps.setInt(1, cuentaId);
            ps.setInt(2, rol.id());
            ps.setInt(3, cuentaId);
            ps.setInt(4, rol.id());
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * Quita el rol solo si se cumplen las reglas:
     * - ADMINISTRADOR: debe quedar al menos otro administrador activo.
     * - CUSTODIO: la cuenta no debe tener fragmentos de elecciones sin escrutar.
     * @return true si se quitó.
     */
    public boolean quitar(int cuentaId, Rol rol) throws SQLException {
        String condicion = switch (rol) {
            case ADMINISTRADOR -> """
                     AND (SELECT COUNT(*) FROM padron.cuenta_rol x WITH (UPDLOCK, HOLDLOCK)
                          JOIN padron.cuenta c ON c.cuenta_id = x.cuenta_id
                          WHERE x.rol_id = 2 AND c.activa = 1 AND x.cuenta_id <> ?) >= 1""";
            case CUSTODIO -> """
                     AND NOT EXISTS (SELECT 1 FROM urna.custodio u
                                     JOIN urna.eleccion e ON e.eleccion_id = u.eleccion_id
                                     WHERE u.cuenta_id = ? AND e.estado <> 'ESCRUTADA')""";
            case VOTANTE -> throw new IllegalArgumentException("El rol VOTANTE no se gestiona aquí");
        };
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(
                     "DELETE FROM padron.cuenta_rol WHERE cuenta_id = ? AND rol_id = ?" + condicion)) {
            ps.setInt(1, cuentaId);
            ps.setInt(2, rol.id());
            ps.setInt(3, cuentaId);
            return ps.executeUpdate() == 1;
        }
    }
}
