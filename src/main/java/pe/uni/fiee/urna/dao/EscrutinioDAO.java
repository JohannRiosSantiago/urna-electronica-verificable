package pe.uni.fiee.urna.dao;

import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.model.FilaResultado;
import pe.uni.fiee.urna.model.ResultadoEscrutinio;
import pe.uni.fiee.urna.util.ConexionBD;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Acceso a datos del escrutinio (módulo M4): tablón, custodios, resultados. */
public class EscrutinioDAO {

    /** Custodio de la elección con el hash del fragmento que se le entregó. */
    public record CustodioFragmento(int cuentaId, String codigoUni, String nombre, int indiceX, byte[] hashFragmento) { }

    public Optional<byte[]> clavePrivadaCifrada(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT clave_privada_cifrada FROM urna.eleccion WHERE eleccion_id = ?")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.ofNullable(rs.getBytes(1)) : Optional.empty();
            }
        }
    }

    public List<CustodioFragmento> custodios(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT uc.cuenta_id, p.codigo_uni, p.nombres + N' ' + p.apellido_paterno,
                            uc.indice_x, uc.hash_fragmento
                     FROM urna.custodio uc
                     JOIN padron.cuenta c  ON c.cuenta_id  = uc.cuenta_id
                     JOIN padron.persona p ON p.persona_id = c.persona_id
                     WHERE uc.eleccion_id = ?
                     ORDER BY uc.indice_x""")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                List<CustodioFragmento> out = new ArrayList<>();
                while (rs.next()) out.add(new CustodioFragmento(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getInt(4), rs.getBytes(5)));
                return out;
            }
        }
    }

    /** Todos los bloques del tablón de la elección, en orden. */
    public List<CadenaVotos.Bloque> bloques(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT secuencia, codigo_seguimiento, iv, voto_cifrado, clave_cifrada, grupo,
                            hash_anterior, hash_bloque
                     FROM urna.tablon WHERE eleccion_id = ? ORDER BY secuencia""")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                List<CadenaVotos.Bloque> out = new ArrayList<>();
                while (rs.next()) out.add(new CadenaVotos.Bloque(rs.getInt(1), rs.getString(2).trim(), rs.getBytes(3),
                        rs.getBytes(4), rs.getBytes(5), rs.getString(6), rs.getBytes(7), rs.getBytes(8)));
                return out;
            }
        }
    }

    /** Cuántos empadronados figuran como "ya votó" (debe coincidir con los bloques del tablón). */
    public int votantes(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT COUNT(*) FROM padron.empadronado WHERE eleccion_id = ? AND estado = 'VOTO'")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /**
     * Guarda el escrutinio, sus participantes y sus resultados, y pasa la elección de
     * CERRADA a ESCRUTADA, todo en UNA transacción.
     * @return false si la elección ya no estaba CERRADA (nada se guarda).
     */
    public boolean guardar(ResultadoEscrutinio r, int ejecutadoPor, List<Integer> participantes) throws SQLException {
        try (Connection cn = ConexionBD.abrir()) {
            cn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = cn.prepareStatement(
                        "UPDATE urna.eleccion SET estado = 'ESCRUTADA' WHERE eleccion_id = ? AND estado = 'CERRADA'")) {
                    ps.setInt(1, r.eleccionId());
                    if (ps.executeUpdate() != 1) { cn.rollback(); return false; }
                }
                try (PreparedStatement ps = cn.prepareStatement("""
                        INSERT INTO urna.escrutinio (eleccion_id, total_votos, hash_ultimo_bloque, cadena_valida,
                                                     ejecutado_por, votos_blanco, votos_rechazados)
                        VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
                    ps.setInt(1, r.eleccionId());
                    ps.setInt(2, r.totalVotos());
                    if (r.hashUltimoBloque() == null) ps.setNull(3, Types.BINARY); else ps.setBytes(3, r.hashUltimoBloque());
                    ps.setBoolean(4, r.cadenaValida());
                    ps.setInt(5, ejecutadoPor);
                    ps.setInt(6, r.votosBlanco());
                    ps.setInt(7, r.votosRechazados());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = cn.prepareStatement(
                        "INSERT INTO urna.escrutinio_participante (eleccion_id, cuenta_id) VALUES (?, ?)")) {
                    for (int cuenta : participantes) {
                        ps.setInt(1, r.eleccionId());
                        ps.setInt(2, cuenta);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                try (PreparedStatement ps = cn.prepareStatement("""
                        INSERT INTO urna.resultado (eleccion_id, opcion_id, votos, votos_docentes,
                                                    votos_estudiantes, porcentaje)
                        VALUES (?, ?, ?, ?, ?, ?)""")) {
                    for (FilaResultado f : r.filas()) {
                        ps.setInt(1, r.eleccionId());
                        ps.setInt(2, f.opcionId());
                        ps.setInt(3, f.votos());
                        if (f.votosDocentes() == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, f.votosDocentes());
                        if (f.votosEstudiantes() == null) ps.setNull(5, Types.INTEGER); else ps.setInt(5, f.votosEstudiantes());
                        if (f.porcentaje() == null) ps.setNull(6, Types.DECIMAL);
                        else ps.setBigDecimal(6, BigDecimal.valueOf(f.porcentaje()).setScale(4, RoundingMode.HALF_UP));
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                cn.commit();
                return true;
            } catch (SQLException e) {
                cn.rollback();
                throw e;
            }
        }
    }

    /** Resultado ya guardado de una elección ESCRUTADA (el veredicto lo calcula el servicio). */
    public Optional<ResultadoEscrutinio> resultado(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir()) {
            ResultadoEscrutinio cab;
            try (PreparedStatement ps = cn.prepareStatement("""
                    SELECT s.fecha, s.total_votos, s.votos_blanco, s.votos_rechazados, s.cadena_valida,
                           s.hash_ultimo_bloque, CAST(CASE WHEN e.peso_docentes IS NULL THEN 0 ELSE 1 END AS BIT)
                    FROM urna.escrutinio s JOIN urna.eleccion e ON e.eleccion_id = s.eleccion_id
                    WHERE s.eleccion_id = ?""")) {
                ps.setInt(1, eleccionId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return Optional.empty();
                    cab = new ResultadoEscrutinio(eleccionId, rs.getTimestamp(1).toLocalDateTime(), rs.getInt(2),
                            rs.getInt(3), rs.getInt(4), rs.getBoolean(5), rs.getBytes(6), rs.getBoolean(7),
                            new ArrayList<>(), new ArrayList<>(), null);
                }
            }
            try (PreparedStatement ps = cn.prepareStatement("""
                    SELECT o.opcion_id, o.numero, o.nombre, o.es_voto_blanco, r.votos, r.votos_docentes,
                           r.votos_estudiantes, r.porcentaje
                    FROM urna.resultado r JOIN urna.opcion o ON o.opcion_id = r.opcion_id
                    WHERE r.eleccion_id = ?
                    ORDER BY o.es_voto_blanco, r.porcentaje DESC, o.numero""")) {
                ps.setInt(1, eleccionId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BigDecimal pct = rs.getBigDecimal(8);
                        cab.filas().add(new FilaResultado(rs.getInt(1), rs.getInt(2), rs.getString(3), rs.getBoolean(4),
                                rs.getInt(5), (Integer) rs.getObject(6), (Integer) rs.getObject(7),
                                pct == null ? null : pct.doubleValue()));
                    }
                }
            }
            try (PreparedStatement ps = cn.prepareStatement("""
                    SELECT p.codigo_uni + N'  ' + p.nombres + N' ' + p.apellido_paterno
                    FROM urna.escrutinio_participante ep
                    JOIN urna.custodio uc ON uc.eleccion_id = ep.eleccion_id AND uc.cuenta_id = ep.cuenta_id
                    JOIN padron.cuenta c  ON c.cuenta_id  = ep.cuenta_id
                    JOIN padron.persona p ON p.persona_id = c.persona_id
                    WHERE ep.eleccion_id = ? ORDER BY uc.indice_x""")) {
                ps.setInt(1, eleccionId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) cab.custodios().add(rs.getString(1));
                }
            }
            return Optional.of(cab);
        }
    }
}
