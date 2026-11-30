package pe.uni.fiee.urna.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Fábrica de conexiones JDBC a SQL Server con el usuario de mínimo privilegio. */
public final class ConexionBD {
    private ConexionBD() { }

    public static Connection abrir() throws SQLException {
        return DriverManager.getConnection(
                Config.get("db.url"), Config.get("db.usuario"), Config.get("db.clave"));
    }
}
