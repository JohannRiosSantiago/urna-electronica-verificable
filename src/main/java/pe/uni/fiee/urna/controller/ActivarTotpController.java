package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import pe.uni.fiee.urna.service.AuthService;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Navegador;

public class ActivarTotpController {
    @FXML private Label lblCuenta;
    @FXML private Label lblSecreto;
    @FXML private TextArea txtUri;
    @FXML private TextField txtCodigo;
    @FXML private Label lblMensaje;

    @FXML
    private void initialize() {
        try {
            AuthService.DatosActivacion d = Servicios.AUTH.prepararActivacionTotp();
            lblCuenta.setText(d.cuenta());
            lblSecreto.setText(d.secretoLegible());
            txtUri.setText(d.uriOtpauth());
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        }
    }

    @FXML
    private void onConfirmar() {
        try {
            Servicios.AUTH.confirmarActivacionTotp(txtCodigo.getText());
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
