package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Navegador;

public class RegistroController {
    @FXML private TextField txtCodigo;
    @FXML private TextField txtCorreo;
    @FXML private PasswordField txtPassword;
    @FXML private PasswordField txtConfirmar;
    @FXML private Label lblMensaje;

    @FXML
    private void onRegistrar() {
        try {
            Servicios.AUTH.registrar(txtCodigo.getText(), txtCorreo.getText(),
                    txtPassword.getText().toCharArray(), txtConfirmar.getText().toCharArray());
            Vistas.exito(lblMensaje, "Cuenta creada. Ahora inicia sesión para activar la verificación en dos pasos.");
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } finally {
            txtPassword.clear();
            txtConfirmar.clear();
        }
    }

    @FXML
    private void onVolver() {
        Navegador.ir(Navegador.LOGIN);
    }
}
