package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Navegador;

public class VerificarTotpController {
    @FXML private TextField txtCodigo;
    @FXML private Label lblMensaje;

    @FXML
    private void onVerificar() {
        try {
            Servicios.AUTH.verificarTotp(txtCodigo.getText());
            Navegador.ir(Navegador.INICIO);
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
            txtCodigo.clear();
        }
    }

    @FXML
    private void onCancelar() {
        Servicios.AUTH.cancelar();
        Navegador.ir(Navegador.LOGIN);
    }
}
