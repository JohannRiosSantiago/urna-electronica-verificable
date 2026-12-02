package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import pe.uni.fiee.urna.model.Comprobante;
import pe.uni.fiee.urna.util.Contexto;
import pe.uni.fiee.urna.util.Navegador;

/** Comprobante del voto: se muestra una sola vez (módulo M3). */
public class ComprobanteController {
    @FXML private Label lblEleccion;
    @FXML private TextField txtCodigo;
    @FXML private Label lblBloque;
    @FXML private Label lblMensaje;

    private Comprobante c;

    @FXML
    private void initialize() {
        c = Contexto.tomarComprobante();
        if (c == null) {
            javafx.application.Platform.runLater(() -> Navegador.ir(Navegador.MIS_ELECCIONES));
            return;
        }
        lblEleccion.setText(c.eleccion());
        txtCodigo.setText(c.codigoSeguimiento());
        lblBloque.setText("Bloque n.º " + c.secuencia() + " del tablón público\nHash: " + c.hashBloque());
    }

    @FXML
    private void onCopiar() {
        if (c == null) return;
        ClipboardContent cc = new ClipboardContent();
        cc.putString(c.codigoSeguimiento());
        Clipboard.getSystemClipboard().setContent(cc);
        Vistas.exito(lblMensaje, "Código copiado. Guárdalo en un lugar seguro.");
    }

    @FXML
    private void onTablon() {
        if (c == null) return;
        Contexto.setCodigoABuscar(c.codigoSeguimiento());
        Navegador.ir(Navegador.TABLON);
    }

    @FXML
    private void onVolver() { Navegador.ir(Navegador.MIS_ELECCIONES); }
}
