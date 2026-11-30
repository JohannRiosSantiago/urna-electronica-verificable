package pe.uni.fiee.urna.dao;

import pe.uni.fiee.urna.model.Persona;
import pe.uni.fiee.urna.util.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** Acceso a padron.persona. Siempre PreparedStatement (nunca SQL concatenado). */
public class PersonaDAO {

    private static final String SQL_POR_CODIGO = """
            SELECT persona_id, codigo_uni, apellido_paterno, apellido_materno, nombres, correo
            FROM padron.persona WHERE codigo_uni = ?""";

    private static final String SQL_ESTAMENTO = """
            SELECT CASE WHEN EXISTS (SELECT 1 FROM padron.docente WHERE persona_id = ?)
                          OR EXISTS (SELECT 1 FROM padron.estudiante_pregrado WHERE persona_id = ?)
                          OR EXISTS (SELECT 1 FROM padron.estudiante_posgrado WHERE persona_id = ?)
                        THEN 1 ELSE 0 END""";

    public Optional<Persona> buscarPorCodigo(String codigo) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_POR_CODIGO)) {
            ps.setString(1, codigo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        }
    }

    /** true si la persona es docente, alumno de pregrado o de posgrado (puede votar). */
    public boolean perteneceAlPadron(int personaId) throws SQLException {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL_ESTAMENTO)) {
            ps.setInt(1, personaId);
            ps.setInt(2, personaId);
            ps.setInt(3, personaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        }
    }

    static Persona mapear(ResultSet rs) throws SQLException {
        return new Persona(rs.getInt("persona_id"), rs.getString("codigo_uni"),
                rs.getString("apellido_paterno"), rs.getString("apellido_materno"),
                rs.getString("nombres"), rs.getString("correo"));
    }
}
