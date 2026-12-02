package pe.uni.fiee.urna.controller;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import pe.uni.fiee.urna.service.ServicioException;

/** Utilidades de presentación de mensajes. */
final class Vistas {
    private Vistas() { }

    static void error(Label l, ServicioException e) {
        if (e.getCause() != null) {
            // detalle técnico solo en consola, nunca en pantalla (OWASP: errores genéricos)
            System.err.println("[error] " + e.getCause());
        }
        error(l, e.getMessage());
    }

    static void error(Label l, String texto) {
        l.getStyleClass().setAll("label", "mensaje-error");
        l.setText(texto);
    }

    static void exito(Label l, String texto) {
        l.getStyleClass().setAll("label", "mensaje-ok");
        l.setText(texto);
    }

    static boolean confirmar(String titulo, String texto) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, texto, ButtonType.OK, ButtonType.CANCEL);
        a.setTitle(titulo);
        a.setHeaderText(titulo);
        return a.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    static void informar(String titulo, String texto) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, texto, ButtonType.OK);
        a.setTitle(titulo);
        a.setHeaderText(titulo);
        a.showAndWait();
    }
}
