module com.example.urna_electronica {
    requires javafx.controls;
    requires javafx.fxml;

    requires org.controlsfx.controls;
    requires com.dlsc.formsfx;

    // Base de datos: JDBC + driver de SQL Server (módulo automático del jar mssql-jdbc)
    requires java.sql;
    requires com.microsoft.sqlserver.jdbc;

    // Plantilla original de IntelliJ (se puede borrar más adelante)
    opens com.example.urna_electronica to javafx.fxml;
    exports com.example.urna_electronica;

    // Urna Electrónica
    exports pe.uni.fiee.urna;                          // JavaFX necesita acceder a App
    opens pe.uni.fiee.urna.controller to javafx.fxml;  // FXMLLoader inyecta los @FXML
}
