package pe.uni.fiee.urna.dao;

import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.model.EleccionPublica;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.FilaResultado;
import pe.uni.fiee.urna.model.TipoEleccion;
import pe.uni.fiee.urna.model.UbicacionVoto;
import pe.uni.fiee.urna.util.ConexionBD;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Lectura del tablón público (módulo M5). Solo consulta las vistas públicas. */
public class TablonDAO {

    private static final String SQL_ELECCION = """
            SELECT eleccion_id, nombre, estado, tipo, facultad_sigla,
                   CAST(CASE WHEN peso_docentes IS NULL THEN 0 ELSE 1 END AS BIT),
                   total_bloques, votos_escrutados, hash_escrutado
            FROM urna.v_eleccion_publica""";

    public List<EleccionPublica> elecciones() throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_ELECCION + " ORDER BY eleccion_id DESC");
             ResultSet rs = ps.executeQuery()) {
            List<EleccionPublica> out = new ArrayList<>();
            while (rs.next()) out.add(mapear(rs));
            return out;
        }
    }

    public Optional<EleccionPublica> eleccion(int id) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_ELECCION + " WHERE eleccion_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        }
    }

    private static EleccionPublica mapear(ResultSet rs) throws SQLException {
        return new EleccionPublica(rs.getInt(1), rs.getString(2), EstadoEleccion.valueOf(rs.getString(3)),
                TipoEleccion.valueOf(rs.getString(4)), rs.getString(5), rs.getBoolean(6), rs.getInt(7),
                (Integer) rs.getObject(8), rs.getBytes(9));
    }

    public List<CadenaVotos.Bloque> bloques(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT secuencia, codigo_seguimiento, iv, voto_cifrado, clave_cifrada, grupo,
                            hash_anterior, hash_bloque
                     FROM urna.v_tablon_publico WHERE eleccion_id = ? ORDER BY secuencia""")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                List<CadenaVotos.Bloque> out = new ArrayList<>();
                while (rs.next()) out.add(new CadenaVotos.Bloque(rs.getInt(1), rs.getString(2).trim(), rs.getBytes(3),
                        rs.getBytes(4), rs.getBytes(5), rs.getString(6), rs.getBytes(7), rs.getBytes(8)));
                return out;
            }
        }
    }

    public Optional<UbicacionVoto> buscarCodigo(String codigo) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT eleccion_id, eleccion, secuencia, hash_bloque
                     FROM urna.v_tablon_publico WHERE codigo_seguimiento = ?""")) {
            ps.setString(1, codigo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(new UbicacionVoto(rs.getInt(1), rs.getString(2), rs.getInt(3), rs.getBytes(4)))
                        : Optional.empty();
            }
        }
    }

    /** Resultados publicados (solo existen para elecciones ESCRUTADAS). */
    public List<FilaResultado> resultados(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT numero, opcion, es_voto_blanco, votos, votos_docentes, votos_estudiantes, porcentaje
                     FROM urna.v_resultado_publico WHERE eleccion_id = ?
                     ORDER BY es_voto_blanco, porcentaje DESC, numero""")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                List<FilaResultado> out = new ArrayList<>();
                while (rs.next()) {
                    BigDecimal pct = rs.getBigDecimal(7);
                    out.add(new FilaResultado(0, rs.getInt(1), rs.getString(2), rs.getBoolean(3), rs.getInt(4),
                            (Integer) rs.getObject(5), (Integer) rs.getObject(6), pct == null ? null : pct.doubleValue()));
                }
                return out;
            }
        }
    }
}
