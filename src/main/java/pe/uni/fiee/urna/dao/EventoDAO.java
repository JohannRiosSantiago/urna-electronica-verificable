package pe.uni.fiee.urna.dao;

import pe.uni.fiee.urna.util.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Registro de eventos de seguridad (padron.evento_seguridad).
 * NUNCA se registran contraseñas, códigos TOTP, secretos ni votos.
 */
public class EventoDAO {

    public enum Tipo {
        LOGIN_FALLIDO, CUENTA_BLOQUEADA, LOGIN_ADMIN, LOGIN_CUSTODIO, ACCESO_DENEGADO,
        CUENTA_REGISTRADA, TOTP_ACTIVADO, PADRON_CARGADO, ELECCION_CREADA, ELECCION_ELIMINADA, CLAVES_GENERADAS,
        ELECCION_ABIERTA, ELECCION_CERRADA, ESCRUTINIO_INICIADO, ESCRUTINIO_FALLIDO,
        ESCRUTINIO_COMPLETADO, CADENA_VERIFICADA, CADENA_INVALIDA, ROL_ASIGNADO, ROL_QUITADO
    }

    private static final String SQL =
            "INSERT INTO padron.evento_seguridad (tipo, cuenta_id, detalle) VALUES (?, ?, ?)";

    /** No lanza excepciones: un fallo al registrar no debe tumbar la app (se informa por consola). */
    public void registrar(Tipo tipo, Integer cuentaId, String detalle) {
        try (Connection cn = ConexionBD.abrir();
             PreparedStatement ps = cn.prepareStatement(SQL)) {
            ps.setString(1, tipo.name());
            if (cuentaId == null) ps.setNull(2, Types.INTEGER); else ps.setInt(2, cuentaId);
            if (detalle == null) ps.setNull(3, Types.NVARCHAR);
            else ps.setNString(3, detalle.length() > 300 ? detalle.substring(0, 300) : detalle);
            ps.executeUpdate();
        } catch (SQLException | RuntimeException e) {
            System.err.println("[evento_seguridad] No se pudo registrar " + tipo + ": " + e.getMessage());
        }
    }
}
