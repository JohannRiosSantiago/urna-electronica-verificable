package pe.uni.fiee.urna.dao;

import pe.uni.fiee.urna.model.CuentaCustodio;
import pe.uni.fiee.urna.model.Eleccion;
import pe.uni.fiee.urna.model.Estamento;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.Facultad;
import pe.uni.fiee.urna.model.NuevaEleccion;
import pe.uni.fiee.urna.model.Opcion;
import pe.uni.fiee.urna.model.TipoEleccion;
import pe.uni.fiee.urna.util.ConexionBD;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Acceso a urna.eleccion, urna.opcion, urna.custodio y al empadronamiento. */
public class EleccionDAO {

    /** Asignación de un fragmento de Shamir a un custodio (solo se guarda el hash). */
    public record AsignacionCustodio(int cuentaId, int indiceX, byte[] hashFragmento) { }

    private static final String SQL_SELECT = """
            SELECT e.eleccion_id, e.nombre, e.descripcion, e.fecha_inicio, e.fecha_fin, e.estado,
                   e.umbral_k, e.total_custodios_n,
                   CAST(CASE WHEN e.clave_publica IS NULL THEN 0 ELSE 1 END AS BIT) AS tiene_claves,
                   (SELECT COUNT(*) FROM padron.empadronado x WHERE x.eleccion_id = e.eleccion_id) AS empadronados,
                   (SELECT COUNT(*) FROM padron.empadronado x
                     WHERE x.eleccion_id = e.eleccion_id AND x.grupo = 'DOCENTE') AS empadronados_docentes,
                   e.tipo, f.sigla AS facultad_sigla, e.peso_docentes, e.peso_estudiantes
            FROM urna.eleccion e
            LEFT JOIN padron.facultad f ON f.facultad_id = e.facultad_id""";

    public List<Eleccion> listar() throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_SELECT + " ORDER BY e.eleccion_id DESC");
             ResultSet rs = ps.executeQuery()) {
            List<Eleccion> out = new ArrayList<>();
            while (rs.next()) out.add(mapear(rs));
            return out;
        }
    }

    public Optional<Eleccion> buscar(int id) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_SELECT + " WHERE e.eleccion_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        }
    }

    /** Crea la elección, el voto en blanco y el padrón de la elección en UNA transacción. */
    public int crear(NuevaEleccion d, int creadaPor) throws SQLException {
        try (Connection cn = ConexionBD.abrir()) {
            cn.setAutoCommit(false);
            try {
                int id;
                try (PreparedStatement ps = cn.prepareStatement("""
                        INSERT INTO urna.eleccion (nombre, descripcion, fecha_inicio, fecha_fin, umbral_k,
                                                   total_custodios_n, creada_por, tipo, facultad_id,
                                                   peso_docentes, peso_estudiantes)
                        OUTPUT inserted.eleccion_id
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")) {
                    ps.setNString(1, d.nombre().trim());
                    if (d.descripcion() == null || d.descripcion().isBlank()) ps.setNull(2, Types.NVARCHAR);
                    else ps.setNString(2, d.descripcion().trim());
                    ps.setTimestamp(3, Timestamp.valueOf(d.inicio()));
                    ps.setTimestamp(4, Timestamp.valueOf(d.fin()));
                    ps.setInt(5, d.k());
                    ps.setInt(6, d.n());
                    ps.setInt(7, creadaPor);
                    ps.setString(8, d.tipo().name());
                    setEnteroONull(ps, 9, d.facultadId());
                    setEnteroONull(ps, 10, d.pesoDocentes());
                    setEnteroONull(ps, 11, d.pesoEstudiantes());
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        id = rs.getInt(1);
                    }
                }
                if (d.incluirVotoBlanco()) {
                    try (PreparedStatement ps = cn.prepareStatement("""
                            INSERT INTO urna.opcion (eleccion_id, numero, nombre, es_voto_blanco)
                            VALUES (?, 99, N'Voto en blanco', 1)""")) {
                        ps.setInt(1, id);
                        ps.executeUpdate();
                    }
                }
                try (PreparedStatement ps = cn.prepareStatement(
                        "INSERT INTO padron.empadronado (eleccion_id, persona_id, grupo) SELECT ?, persona_id, grupo FROM ("
                                + sqlPadron(d.estamentos(), d.facultadId() != null) + ") AS t")) {
                    ps.setInt(1, id);
                    setParametrosPadron(ps, 2, d.estamentos(), d.facultadId());
                    ps.executeUpdate();
                }
                cn.commit();
                return id;
            } catch (SQLException e) {
                cn.rollback();
                throw e;
            }
        }
    }

    /**
     * Arma el padrón (persona_id, grupo) a partir de los estamentos y la facultad.
     * Una persona que aparece en varios estamentos queda una sola vez; si es docente,
     * vota como DOCENTE.
     */
    static String sqlPadron(Set<Estamento> estamentos, boolean porFacultad) {
        StringBuilder union = new StringBuilder();
        for (Estamento e : Estamento.values()) {
            if (!estamentos.contains(e)) continue;
            if (union.length() > 0) union.append(" UNION ALL ");
            union.append(e.sql(porFacultad));
        }
        return "SELECT persona_id, CASE WHEN MAX(CASE grupo WHEN 'DOCENTE' THEN 1 ELSE 0 END) = 1"
                + " THEN 'DOCENTE' ELSE 'ESTUDIANTE' END AS grupo FROM (" + union + ") AS u GROUP BY persona_id";
    }

    private static void setParametrosPadron(PreparedStatement ps, int desde, Set<Estamento> estamentos,
                                            Integer facultadId) throws SQLException {
        if (facultadId == null) return;
        int i = desde;
        for (Estamento e : Estamento.values()) {
            if (estamentos.contains(e)) ps.setInt(i++, facultadId);
        }
    }

    /** Vista previa del padrón: {docentes, estudiantes} que quedarían habilitados. */
    public int[] contarPadron(Set<Estamento> estamentos, Integer facultadId) throws SQLException {
        if (estamentos.isEmpty()) return new int[]{0, 0};
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT SUM(CASE grupo WHEN 'DOCENTE' THEN 1 ELSE 0 END), SUM(CASE grupo WHEN 'ESTUDIANTE' THEN 1 ELSE 0 END) FROM ("
                             + sqlPadron(estamentos, facultadId != null) + ") AS t")) {
            setParametrosPadron(ps, 1, estamentos, facultadId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new int[]{rs.getInt(1), rs.getInt(2)};
            }
        }
    }

    public List<Facultad> facultades() throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("SELECT facultad_id, sigla, nombre FROM padron.facultad ORDER BY sigla");
             ResultSet rs = ps.executeQuery()) {
            List<Facultad> out = new ArrayList<>();
            while (rs.next()) out.add(new Facultad(rs.getInt(1), rs.getString(2), rs.getString(3)));
            return out;
        }
    }

    private static void setEnteroONull(PreparedStatement ps, int i, Integer v) throws SQLException {
        if (v == null) ps.setNull(i, Types.TINYINT); else ps.setInt(i, v);
    }

    public List<Opcion> opciones(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT opcion_id, eleccion_id, numero, nombre, descripcion, es_voto_blanco
                     FROM urna.opcion WHERE eleccion_id = ? ORDER BY numero""")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Opcion> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(new Opcion(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getString(4),
                            rs.getString(5), rs.getBoolean(6)));
                }
                return out;
            }
        }
    }

    /**
     * Agrega una lista con el siguiente número libre. Solo si la elección está en BORRADOR
     * (el HAVING EXISTS hace que no se inserte nada en otro estado).
     * @return true si se agregó.
     */
    public boolean agregarOpcion(int eleccionId, String nombre, String descripcion) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     INSERT INTO urna.opcion (eleccion_id, numero, nombre, descripcion, es_voto_blanco)
                     SELECT ?, ISNULL(MAX(numero), 0) + 1, ?, ?, 0
                     FROM urna.opcion WITH (UPDLOCK, HOLDLOCK)
                     WHERE eleccion_id = ? AND es_voto_blanco = 0
                     HAVING ISNULL(MAX(numero), 0) < 98
                        AND EXISTS (SELECT 1 FROM urna.eleccion WHERE eleccion_id = ? AND estado = 'BORRADOR')""")) {
            ps.setInt(1, eleccionId);
            ps.setNString(2, nombre);
            if (descripcion == null || descripcion.isBlank()) ps.setNull(3, Types.NVARCHAR);
            else ps.setNString(3, descripcion);
            ps.setInt(4, eleccionId);
            ps.setInt(5, eleccionId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean eliminarOpcion(int eleccionId, int opcionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     DELETE FROM urna.opcion
                     WHERE opcion_id = ? AND eleccion_id = ?
                       AND EXISTS (SELECT 1 FROM urna.eleccion WHERE eleccion_id = ? AND estado = 'BORRADOR')""")) {
            ps.setInt(1, opcionId);
            ps.setInt(2, eleccionId);
            ps.setInt(3, eleccionId);
            return ps.executeUpdate() == 1;
        }
    }

    /** Cuentas activas con rol CUSTODIO. */
    public List<CuentaCustodio> cuentasCustodio() throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT c.cuenta_id, p.codigo_uni, p.nombres + N' ' + p.apellido_paterno
                     FROM padron.cuenta c
                     JOIN padron.cuenta_rol cr ON cr.cuenta_id = c.cuenta_id AND cr.rol_id = 3
                     JOIN padron.persona p ON p.persona_id = c.persona_id
                     WHERE c.activa = 1
                     ORDER BY p.codigo_uni""");
             ResultSet rs = ps.executeQuery()) {
            List<CuentaCustodio> out = new ArrayList<>();
            while (rs.next()) out.add(new CuentaCustodio(rs.getInt(1), rs.getString(2), rs.getString(3), null));
            return out;
        }
    }

    /** Custodios ya asignados a la elección (con su índice de fragmento). */
    public List<CuentaCustodio> custodiosAsignados(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT uc.cuenta_id, p.codigo_uni, p.nombres + N' ' + p.apellido_paterno, uc.indice_x
                     FROM urna.custodio uc
                     JOIN padron.cuenta c ON c.cuenta_id = uc.cuenta_id
                     JOIN padron.persona p ON p.persona_id = c.persona_id
                     WHERE uc.eleccion_id = ?
                     ORDER BY uc.indice_x""")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                List<CuentaCustodio> out = new ArrayList<>();
                while (rs.next()) out.add(new CuentaCustodio(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getInt(4)));
                return out;
            }
        }
    }

    /**
     * Guarda la clave pública, la privada cifrada y los hashes de los fragmentos en UNA
     * transacción. Falla si la elección ya no está en BORRADOR o ya tenía claves.
     */
    public void guardarClaves(int eleccionId, byte[] publica, byte[] privadaCifrada,
                              List<AsignacionCustodio> asignaciones) throws SQLException {
        try (Connection cn = ConexionBD.abrir()) {
            cn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = cn.prepareStatement("""
                        UPDATE urna.eleccion SET clave_publica = ?, clave_privada_cifrada = ?
                        WHERE eleccion_id = ? AND estado = 'BORRADOR' AND clave_publica IS NULL""")) {
                    ps.setBytes(1, publica);
                    ps.setBytes(2, privadaCifrada);
                    ps.setInt(3, eleccionId);
                    if (ps.executeUpdate() != 1) throw new SQLException("La elección ya tiene claves o no está en BORRADOR");
                }
                try (PreparedStatement ps = cn.prepareStatement("""
                        INSERT INTO urna.custodio (eleccion_id, cuenta_id, indice_x, hash_fragmento)
                        VALUES (?, ?, ?, ?)""")) {
                    for (AsignacionCustodio a : asignaciones) {
                        ps.setInt(1, eleccionId);
                        ps.setInt(2, a.cuentaId());
                        ps.setInt(3, a.indiceX());
                        ps.setBytes(4, a.hashFragmento());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                cn.commit();
            } catch (SQLException e) {
                cn.rollback();
                throw e;
            }
        }
    }

    /** Cambio de estado atómico: solo pasa si el estado actual es el esperado. */
    public boolean cambiarEstado(int eleccionId, EstadoEleccion desde, EstadoEleccion hacia) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(
                     "UPDATE urna.eleccion SET estado = ? WHERE eleccion_id = ? AND estado = ?")) {
            ps.setString(1, hacia.name());
            ps.setInt(2, eleccionId);
            ps.setString(3, desde.name());
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * Elimina una elección en BORRADOR con todo lo que depende de ella. La verificación del
     * estado la hace el procedimiento almacenado dentro de la BD (la app no tiene DELETE).
     * @return true si se eliminó.
     */
    public boolean eliminarBorrador(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             CallableStatement cs = cn.prepareCall("{call urna.sp_eliminar_eleccion_borrador(?)}")) {
            cs.setInt(1, eleccionId);
            try (ResultSet rs = cs.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    private static Eleccion mapear(ResultSet rs) throws SQLException {
        int pd = rs.getInt("peso_docentes");
        Integer pesoDoc = rs.wasNull() ? null : pd;
        int pe = rs.getInt("peso_estudiantes");
        Integer pesoEst = rs.wasNull() ? null : pe;
        return new Eleccion(rs.getInt("eleccion_id"), rs.getString("nombre"), rs.getString("descripcion"),
                rs.getTimestamp("fecha_inicio").toLocalDateTime(), rs.getTimestamp("fecha_fin").toLocalDateTime(),
                EstadoEleccion.valueOf(rs.getString("estado")), rs.getInt("umbral_k"),
                rs.getInt("total_custodios_n"), rs.getBoolean("tiene_claves"), rs.getInt("empadronados"),
                TipoEleccion.valueOf(rs.getString("tipo")), rs.getString("facultad_sigla"), pesoDoc, pesoEst,
                rs.getInt("empadronados_docentes"));
    }
}
