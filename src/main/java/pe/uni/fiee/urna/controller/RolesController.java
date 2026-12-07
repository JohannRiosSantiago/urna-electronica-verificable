package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import pe.uni.fiee.urna.model.CuentaRoles;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.service.AccesoDenegadoException;
import pe.uni.fiee.urna.service.RolService;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Navegador;

import java.util.Optional;

/** Pantalla "Roles y custodios" del administrador (CIB-24). */
public class RolesController {
    @FXML private ListView<CuentaRoles> lstCuentas;
    @FXML private TextField txtCodigo;
    @FXML private Label lblCuenta;
    @FXML private Button btnDarAdmin;
    @FXML private Button btnQuitarAdmin;
    @FXML private Button btnDarCustodio;
    @FXML private Button btnQuitarCustodio;
    @FXML private Label lblMensaje;

    private final RolService servicio = Servicios.ROLES;
    private CuentaRoles actual;

    private interface Accion { void ejecutar() throws ServicioException; }

    @FXML
    private void initialize() {
        lstCuentas.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> {
            if (ahora == null) return;
            lblMensaje.setText("");
            txtCodigo.setText(ahora.codigoUni());
            mostrar(ahora);
        });
        mostrar(null);
        ejecutar(this::cargarLista);
    }

    private void cargarLista() throws ServicioException {
        lstCuentas.getItems().setAll(servicio.cuentasConRoles());
    }

    private void mostrar(CuentaRoles c) {
        actual = c;
        if (c == null) {
            lblCuenta.setText("Busca una cuenta por su código UNI o elígela de la lista.");
        } else {
            lblCuenta.setText(c.nombre() + "\n" + c.codigoUni() + "  ·  " + c.correo()
                    + "\nRoles: " + c.rolesTexto()
                    + "\nSegundo factor (TOTP): " + (c.totpActivo() ? "activado" : "pendiente (lo activa en su primer ingreso)")
                    + (c.activa() ? "" : "\nCUENTA DESACTIVADA"));
        }
        boolean hay = c != null;
        btnDarAdmin.setDisable(!hay || c.tiene(Rol.ADMINISTRADOR));
        btnQuitarAdmin.setDisable(!hay || !c.tiene(Rol.ADMINISTRADOR));
        btnDarCustodio.setDisable(!hay || c.tiene(Rol.CUSTODIO));
        btnQuitarCustodio.setDisable(!hay || !c.tiene(Rol.CUSTODIO));
    }

    @FXML
    private void onBuscar() {
        lblMensaje.setText("");
        ejecutar(() -> mostrar(servicio.buscar(txtCodigo.getText())));
    }

    @FXML private void onDarAdmin() { asignar(Rol.ADMINISTRADOR); }
    @FXML private void onDarCustodio() { asignar(Rol.CUSTODIO); }
    @FXML private void onQuitarAdmin() { quitar(Rol.ADMINISTRADOR); }
    @FXML private void onQuitarCustodio() { quitar(Rol.CUSTODIO); }

    private void asignar(Rol rol) {
        if (actual == null) return;
        CuentaRoles c = actual;
        Optional<String> aviso = RolService.advertencia(c, rol);
        String texto = "¿Dar el rol " + rol + " a " + c.codigoUni() + " " + c.nombre() + "?"
                + aviso.map(a -> "\n\n⚠ Separación de funciones: " + a + "\nSolo hazlo si el comité lo aprobó.").orElse("")
                + "\n\nEl cambio vale desde su próximo inicio de sesión.";
        if (!Vistas.confirmar("Dar rol " + rol, texto)) return;
        ejecutar(() -> {
            servicio.asignar(c.codigoUni(), rol);
            refrescar(c.codigoUni());
            Vistas.exito(lblMensaje, "Rol " + rol + " asignado a " + c.codigoUni() + ".");
        });
    }

    private void quitar(Rol rol) {
        if (actual == null) return;
        CuentaRoles c = actual;
        if (!Vistas.confirmar("Quitar rol " + rol, "¿Quitar el rol " + rol + " a " + c.codigoUni() + " "
                + c.nombre() + "?\n\nEl cambio vale desde su próximo inicio de sesión.")) return;
        ejecutar(() -> {
            servicio.quitar(c.codigoUni(), rol);
            refrescar(c.codigoUni());
            Vistas.exito(lblMensaje, "Rol " + rol + " quitado a " + c.codigoUni() + ".");
        });
    }

    private void refrescar(String codigo) throws ServicioException {
        cargarLista();
        mostrar(servicio.buscar(codigo));
    }

    @FXML
    private void onVolver() { Navegador.ir(Navegador.ADMIN); }

    private void ejecutar(Accion a) {
        try {
            a.ejecutar();
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            Navegador.ir(Navegador.LOGIN);
        }
    }
}
