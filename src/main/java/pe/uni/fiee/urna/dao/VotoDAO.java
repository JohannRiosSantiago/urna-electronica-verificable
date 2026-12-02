package pe.uni.fiee.urna.dao;

import pe.uni.fiee.urna.crypto.Boleta;
import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.model.EleccionVotante;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.GrupoVoto;
import pe.uni.fiee.urna.model.TipoEleccion;
import pe.uni.fiee.urna.util.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Módulo M3: credencial de un solo uso y registro del voto en el tablón. */
public class VotoDAO {

    /** Resultado de la transacción del voto. */
    public record VotoRegistrado(int secuencia, byte[] hashBloque) { }

    /** Por qué no se registró un voto (para dar un mensaje claro). */
    public static class VotoRechazado extends Exception {
        public VotoRechazado(String motivo) { super(motivo); }
    }

    /** Elecciones (que ya no están en borrador) donde la persona está empadronada. */
    public List<EleccionVotante> misElecciones(int personaId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement("""
                     SELECT e.eleccion_id, e.nombre, e.tipo, f.sigla, e.fecha_inicio, e.fecha_fin, e.estado,
                            x.estado AS estado_votante, x.grupo,
                            CAST(CASE WHEN e.peso_docentes IS NULL THEN 0 ELSE 1 END AS BIT) AS ponderada
                     FROM padron.empadronado x
                     JOIN urna.eleccion e ON e.eleccion_id = x.eleccion_id
                     LEFT JOIN padron.facultad f ON f.facultad_id = e.facultad_id
                     WHERE x.persona_id = ? AND e.estado <> 'BORRADOR'
                     ORDER BY CASE e.estado WHEN 'ABIERTA' THEN 0 ELSE 1 END, e.fecha_inicio""")) {
            ps.setInt(1, personaId);
            try (ResultSet rs = ps.executeQuery()) {
                List<EleccionVotante> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(new EleccionVotante(rs.getInt(1), rs.getString(2), TipoEleccion.valueOf(rs.getString(3)),
                            rs.getString(4), rs.getTimestamp(5).toLocalDateTime(), rs.getTimestamp(6).toLocalDateTime(),
                            EstadoEleccion.valueOf(rs.getString(7)), rs.getString(8),
                            GrupoVoto.valueOf(rs.getString(9)), rs.getBoolean(10)));
                }
                return out;
            }
        }
    }

    public Optional<byte[]> clavePublica(int eleccionId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(
                     "SELECT clave_publica FROM urna.eleccion WHERE eleccion_id = ? AND estado = 'ABIERTA'")) {
            ps.setInt(1, eleccionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.ofNullable(rs.getBytes(1)) : Optional.empty();
            }
        }
    }

    /**
     * Emite una credencial de un solo uso: guarda solo el SHA-256 del token, sin votante
     * ni fecha. Marca al empadronado como CREDENCIAL_EMITIDA (si aún no votó).
     */
    public boolean emitirCredencial(int eleccionId, int personaId, byte[] hashToken) throws SQLException {
        try (Connection cn = ConexionBD.abrir()) {
            cn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = cn.prepareStatement("""
                        UPDATE padron.empadronado SET estado = 'CREDENCIAL_EMITIDA'
                        WHERE eleccion_id = ? AND persona_id = ? AND estado <> 'VOTO'
                          AND EXISTS (SELECT 1 FROM urna.eleccion WHERE eleccion_id = ? AND estado = 'ABIERTA')""")) {
                    ps.setInt(1, eleccionId);
                    ps.setInt(2, personaId);
                    ps.setInt(3, eleccionId);
                    if (ps.executeUpdate() != 1) { cn.rollback(); return false; }
                }
                try (PreparedStatement ps = cn.prepareStatement(
                        "INSERT INTO urna.credencial (hash_token, eleccion_id) VALUES (?, ?)")) {
                    ps.setBytes(1, hashToken);
                    ps.setInt(2, eleccionId);
                    ps.executeUpdate();
                }
                cn.commit();
                return true;
            } catch (SQLException e) {
                cn.rollback();
                throw e;
            }
        }
    }

    /**
     * La transacción del voto (todo o nada):
     *  1. La elección sigue ABIERTA (se bloquea su fila: nadie la cierra a mitad del voto).
     *  2. La opción pertenece a la elección.
     *  3. El empadronado pasa de CREDENCIAL_EMITIDA a VOTO (debe afectar 1 fila).
     *  4. La credencial pasa de no usada a usada (debe afectar 1 fila).
     *  5. Se lee el último bloque con bloqueo y se inserta el nuevo, encadenado.
     * El bloque NO guarda quién votó; solo el voto cifrado y, si la elección es
     * ponderada, el grupo (DOCENTE/ESTUDIANTE).
     */
    public VotoRegistrado registrarVoto(int eleccionId, int personaId, byte[] hashToken, int opcionId,
                                        GrupoVoto grupoEsperado, String grupoEnTablon, String codigo,
                                        Boleta.Cifrada boleta) throws SQLException, VotoRechazado {
        try (Connection cn = ConexionBD.abrir()) {
            cn.setAutoCommit(false);
            try {
                // 1. Elección abierta (UPDLOCK: un "cerrar" concurrente espera a que termine este voto)
                try (PreparedStatement ps = cn.prepareStatement(
                        "SELECT estado FROM urna.eleccion WITH (UPDLOCK, HOLDLOCK) WHERE eleccion_id = ?")) {
                    ps.setInt(1, eleccionId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next() || !"ABIERTA".equals(rs.getString(1)))
                            throw new VotoRechazado("La votación ya no está abierta.");
                    }
                }
                // 2. Opción válida
                try (PreparedStatement ps = cn.prepareStatement(
                        "SELECT 1 FROM urna.opcion WHERE opcion_id = ? AND eleccion_id = ?")) {
                    ps.setInt(1, opcionId);
                    ps.setInt(2, eleccionId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new VotoRechazado("La opción elegida no pertenece a esta elección.");
                    }
                }
                // 3. Un voto por persona
                try (PreparedStatement ps = cn.prepareStatement("""
                        UPDATE padron.empadronado SET estado = 'VOTO'
                        OUTPUT inserted.grupo
                        WHERE eleccion_id = ? AND persona_id = ? AND estado = 'CREDENCIAL_EMITIDA'""")) {
                    ps.setInt(1, eleccionId);
                    ps.setInt(2, personaId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) throw new VotoRechazado("Ya votaste en esta elección.");
                        if (!grupoEsperado.name().equals(rs.getString(1)))
                            throw new VotoRechazado("Tu grupo de voto cambió. Vuelve a abrir la papeleta.");
                    }
                }
                // 4. Credencial de un solo uso
                try (PreparedStatement ps = cn.prepareStatement("""
                        UPDATE urna.credencial SET usada = 1
                        WHERE hash_token = ? AND eleccion_id = ? AND usada = 0""")) {
                    ps.setBytes(1, hashToken);
                    ps.setInt(2, eleccionId);
                    if (ps.executeUpdate() != 1) throw new VotoRechazado("La credencial ya fue usada o no es válida.");
                }
                // 5. Último bloque (bloqueado) y nuevo bloque encadenado
                int secuencia = 1;
                byte[] anterior = CadenaVotos.GENESIS;
                try (PreparedStatement ps = cn.prepareStatement("""
                        SELECT TOP 1 secuencia, hash_bloque FROM urna.tablon WITH (UPDLOCK, HOLDLOCK)
                        WHERE eleccion_id = ? ORDER BY secuencia DESC""")) {
                    ps.setInt(1, eleccionId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            secuencia = rs.getInt(1) + 1;
                            anterior = rs.getBytes(2);
                        }
                    }
                }
                byte[] hash = CadenaVotos.hashBloque(eleccionId, secuencia, codigo, boleta.iv(),
                        boleta.votoCifrado(), boleta.claveCifrada(), grupoEnTablon, anterior);
                try (PreparedStatement ps = cn.prepareStatement("""
                        INSERT INTO urna.tablon (eleccion_id, secuencia, codigo_seguimiento, iv, voto_cifrado,
                                                 clave_cifrada, hash_anterior, hash_bloque, grupo)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""")) {
                    ps.setInt(1, eleccionId);
                    ps.setInt(2, secuencia);
                    ps.setString(3, codigo);
                    ps.setBytes(4, boleta.iv());
                    ps.setBytes(5, boleta.votoCifrado());
                    ps.setBytes(6, boleta.claveCifrada());
                    ps.setBytes(7, anterior);
                    ps.setBytes(8, hash);
                    if (grupoEnTablon == null) ps.setNull(9, Types.VARCHAR); else ps.setString(9, grupoEnTablon);
                    ps.executeUpdate();
                }
                cn.commit();
                return new VotoRegistrado(secuencia, hash);
            } catch (SQLException | VotoRechazado | RuntimeException e) {
                cn.rollback();
                throw e;
            }
        }
    }
}
