package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.model.UsuarioSesion;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Navegador;
import pe.uni.fiee.urna.util.Sesion;

import java.util.stream.Collectors;

/**
 * Pantalla principal según el rol. Los botones solo se muestran/ocultan por
 * comodidad: la verificación real del rol está en Autorizador (capa de servicio).
 */
public class InicioController {
    @FXML private Label lblBienvenida;
    @FXML private Label lblRoles;
    @FXML private Label lblMensaje;
    @FXML private Button btnVotar;
    @FXML private Button btnAdministrar;
    @FXML private Button btnCustodio;

    @FXML
    private void initialize() {
        UsuarioSesion u = Sesion.actual().orElse(null);
        if (u == null) {               // sesión expirada o inexistente
            javafx.application.Platform.runLater(() -> Navegador.ir(Navegador.LOGIN));
            return;
        }
        lblBienvenida.setText("Hola, " + u.persona().nombres());
        lblRoles.setText("Rol: " + u.roles().stream().map(Enum::name).sorted().collect(Collectors.joining(", ")));
        mostrar(btnVotar, u.roles().contains(Rol.VOTANTE));
        mostrar(btnAdministrar, u.roles().contains(Rol.ADMINISTRADOR));
        mostrar(btnCustodio, u.roles().contains(Rol.CUSTODIO));
    }

    @FXML
    private void onVotar() {
        if (Sesion.tieneRol(Rol.VOTANTE)) Navegador.ir(Navegador.MIS_ELECCIONES);
        else Navegador.ir(Navegador.LOGIN);
    }

    @FXML
    private void onAdministrar() {
        if (Sesion.tieneRol(Rol.ADMINISTRADOR)) Navegador.ir(Navegador.ADMIN);
        else Navegador.ir(Navegador.LOGIN);
    }

    @FXML
    private void onCustodio() { pendiente("Escrutinio k de n (UEV: módulo M4)"); }

    @FXML
    private void onCerrarSesion() {
        Servicios.AUTH.cerrarSesion();
        Navegador.ir(Navegador.LOGIN);
    }

    private void pendiente(String modulo) {
        if (Sesion.actual().isEmpty()) { Navegador.ir(Navegador.LOGIN); return; }
        Vistas.exito(lblMensaje, modulo + " — en construcción.");
    }

    private static void mostrar(Button b, boolean visible) {
        b.setVisible(visible);
        b.setManaged(visible);
    }
}
