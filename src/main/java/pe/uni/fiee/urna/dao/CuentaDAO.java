package pe.uni.fiee.urna.dao;

import pe.uni.fiee.urna.model.Cuenta;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.util.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/** Acceso a padron.cuenta y padron.cuenta_rol. */
public class CuentaDAO {

    private static final String SQL_POR_CODIGO = """
            SELECT c.cuenta_id, c.password_hash, c.password_sal, c.password_iteraciones,
                   c.totp_secreto_cifrado, c.totp_activo, c.activa,
                   CAST(CASE WHEN c.bloqueada_hasta > SYSDATETIME() THEN 1 ELSE 0 END AS BIT) AS bloqueada,
                   p.persona_id, p.codigo_uni, p.apellido_paterno, p.apellido_materno, p.nombres, p.correo
            FROM padron.cuenta c
            JOIN padron.persona p ON p.persona_id = c.persona_id
            WHERE p.codigo_uni = ?""";

    private static final String SQL_EXISTE = "SELECT 1 FROM padron.cuenta WHERE persona_id = ?";

    private static final String SQL_ROLES = "SELECT rol_id FROM padron.cuenta_rol WHERE cuenta_id = ?";

    /*
     * Suma un intento fallido. Al llegar al máximo, reinicia el contador y bloquea la
     * cuenta N minutos. En SQL Server todas las expresiones del SET usan los valores
     * ANTERIORES de la fila, por eso los CASE comparan "intentos_fallidos + 1".
     */
    private static final String SQL_FALLO = """
            UPDATE padron.cuenta
            SET intentos_fallidos = CASE WHEN intentos_fallidos + 1 >= ? THEN 0 ELSE intentos_fallidos + 1 END,
                bloqueada_hasta   = CASE WHEN intentos_fallidos + 1 >= ? THEN DATEADD(MINUTE, ?, SYSDATETIME())
                                         ELSE bloqueada_hasta END
            OUTPUT CAST(CASE WHEN deleted.intentos_fallidos + 1 >= ? THEN 1 ELSE 0 END AS BIT)
            WHERE cuenta_id = ?""";

    private static final String SQL_REINICIAR =
            "UPDATE padron.cuenta SET intentos_fallidos = 0, bloqueada_hasta = NULL WHERE cuenta_id = ?";

    private static final String SQL_ACTIVAR_TOTP =
            "UPDATE padron.cuenta SET totp_secreto_cifrado = ?, totp_activo = 1 WHERE cuenta_id = ?";

    private static final String SQL_CREAR = """
            INSERT INTO padron.cuenta (persona_id, password_hash, password_sal, password_iteraciones)
            OUTPUT inserted.cuenta_id
            VALUES (?, ?, ?, ?)""";

    private static final String SQL_ASIGNAR_ROL =
            "INSERT INTO padron.cuenta_rol (cuenta_id, rol_id) VALUES (?, ?)";

    public Optional<Cuenta> buscarPorCodigo(String codigo) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_POR_CODIGO)) {
            ps.setString(1, codigo);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Cuenta(rs.getInt("cuenta_id"), PersonaDAO.mapear(rs),
                        rs.getBytes("password_hash"), rs.getBytes("password_sal"),
                        rs.getInt("password_iteraciones"), rs.getBytes("totp_secreto_cifrado"),
                        rs.getBoolean("totp_activo"), rs.getBoolean("bloqueada"), rs.getBoolean("activa")));
            }
        }
    }

    public boolean existeParaPersona(int personaId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_EXISTE)) {
            ps.setInt(1, personaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Set<Rol> roles(int cuentaId) throws SQLException {
        Set<Rol> roles = EnumSet.noneOf(Rol.class);
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_ROLES)) {
            ps.setInt(1, cuentaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) roles.add(Rol.deId(rs.getInt(1)));
            }
        }
        return roles;
    }

    /** @return true si con este fallo la cuenta quedó bloqueada. */
    public boolean registrarFallo(int cuentaId, int maxIntentos, int minutosBloqueo) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_FALLO)) {
            ps.setInt(1, maxIntentos);
            ps.setInt(2, maxIntentos);
            ps.setInt(3, minutosBloqueo);
            ps.setInt(4, maxIntentos);
            ps.setInt(5, cuentaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    public void reiniciarIntentos(int cuentaId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_REINICIAR)) {
            ps.setInt(1, cuentaId);
            ps.executeUpdate();
        }
    }

    public void activarTotp(int cuentaId, byte[] secretoCifrado) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_ACTIVAR_TOTP)) {
            ps.setBytes(1, secretoCifrado);
            ps.setInt(2, cuentaId);
            if (ps.executeUpdate() != 1) throw new SQLException("No se actualizó la cuenta " + cuentaId);
        }
    }

    /** Crea la cuenta y le asigna el rol en UNA transacción (todo o nada). */
    public int crear(int personaId, byte[] hash, byte[] sal, int iteraciones, Rol rol) throws SQLException {
        try (Connection cn = ConexionBD.abrir()) {
            cn.setAutoCommit(false);
            try {
                int cuentaId;
                try (PreparedStatement ps = cn.prepareStatement(SQL_CREAR)) {
                    ps.setInt(1, personaId);
                    ps.setBytes(2, hash);
                    ps.setBytes(3, sal);
                    ps.setInt(4, iteraciones);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new SQLException("No se generó cuenta_id");
                        cuentaId = rs.getInt(1);
                    }
                }
                try (PreparedStatement ps = cn.prepareStatement(SQL_ASIGNAR_ROL)) {
                    ps.setInt(1, cuentaId);
                    ps.setInt(2, rol.id());
                    ps.executeUpdate();
                }
                cn.commit();
                return cuentaId;
            } catch (SQLException e) {
                cn.rollback();
                throw e;
            }
        }
    }

}
