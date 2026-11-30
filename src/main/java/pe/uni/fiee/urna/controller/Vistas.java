package pe.uni.fiee.urna.controller;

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
        l.getStyleClass().setAll("label", "mensaje-error");
        l.setText(e.getMessage());
    }

    static void exito(Label l, String texto) {
        l.getStyleClass().setAll("label", "mensaje-ok");
        l.setText(texto);
    }
}
