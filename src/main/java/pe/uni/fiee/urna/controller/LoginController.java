package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import pe.uni.fiee.urna.service.AuthService;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Navegador;

public class LoginController {
    @FXML private TextField txtCodigo;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblMensaje;

    @FXML
    private void onIngresar() {
        try {
            AuthService.Paso paso = Servicios.AUTH.iniciarSesion(txtCodigo.getText(),
                    txtPassword.getText().toCharArray());
            Navegador.ir(paso == AuthService.Paso.VERIFICAR_TOTP ? Navegador.VERIFICAR_TOTP : Navegador.ACTIVAR_TOTP);
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } finally {
            txtPassword.clear();
        }
    }

    @FXML
    private void onIrTablon() { Navegador.ir(Navegador.TABLON); }

    @FXML
    private void onIrRegistro() {
        Navegador.ir(Navegador.REGISTRO);
    }
}
