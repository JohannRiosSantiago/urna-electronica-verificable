package pe.uni.fiee.urna.controller;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.stage.DirectoryChooser;
import pe.uni.fiee.urna.model.CuentaCustodio;
import pe.uni.fiee.urna.model.Eleccion;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.Opcion;
import pe.uni.fiee.urna.service.AccesoDenegadoException;
import pe.uni.fiee.urna.service.EleccionService;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Contexto;
import pe.uni.fiee.urna.util.Navegador;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/** Pantalla del administrador (módulo M2): elecciones, opciones, claves y estados. */
public class AdminController {
    @FXML private ListView<Eleccion> lstElecciones;
    @FXML private Label lblTitulo;
    @FXML private Label lblEstado;
    @FXML private Label lblDetalle;
    @FXML private ListView<Opcion> lstOpciones;
    @FXML private TextField txtOpcion;
    @FXML private Button btnAgregarOpcion;
    @FXML private Button btnQuitarOpcion;
    @FXML private Label lblCustodios;
    @FXML private ListView<CuentaCustodio> lstCustodios;
    @FXML private Button btnGenerar;
    @FXML private Button btnAbrir;
    @FXML private Button btnCerrar;
    @FXML private Button btnEliminar;
    @FXML private Button btnEscrutinio;
    @FXML private Label lblMensaje;
    @FXML private MenuItem miEliminar;
    @FXML private MenuItem miGenerar;
    @FXML private MenuItem miAbrir;
    @FXML private MenuItem miCerrar;
    @FXML private MenuItem miEscrutinio;

    private final EleccionService servicio = Servicios.ELECCIONES;
    private Eleccion actual;

    private interface Accion { void ejecutar() throws ServicioException; }

    @FXML
    private void initialize() {
        lstCustodios.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        // Cada opción del menú se habilita igual que su botón, según el estado de la elección
        miEliminar.disableProperty().bind(btnEliminar.disableProperty());
        miGenerar.disableProperty().bind(btnGenerar.disableProperty());
        miAbrir.disableProperty().bind(btnAbrir.disableProperty());
        miCerrar.disableProperty().bind(btnCerrar.disableProperty());
        miEscrutinio.disableProperty().bind(btnEscrutinio.disableProperty());
        lstElecciones.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> {
            lblMensaje.setText("");          // el mensaje de la acción anterior no se arrastra
            if (ahora != null) ejecutar(() -> mostrar(ahora.id()));
        });
        ejecutar(() -> cargar(Contexto.tomarEleccionSeleccionada()));
    }

    // ------------------------------------------------------------ carga
    private void cargar(Integer seleccionar) throws ServicioException {
        List<Eleccion> lista = servicio.listar();
        lstElecciones.getSelectionModel().clearSelection();   // así el select de abajo siempre refresca el detalle
        lstElecciones.getItems().setAll(lista);
        Eleccion elegir = lista.stream()
                .filter(e -> seleccionar != null && e.id() == seleccionar)
                .findFirst().orElse(lista.isEmpty() ? null : lista.get(0));
        if (elegir != null) lstElecciones.getSelectionModel().select(elegir);
        else limpiarDetalle();
    }

    private void mostrar(int id) throws ServicioException {
        actual = servicio.buscar(id);
        lblTitulo.setText(actual.nombre());
        lblEstado.setText("Estado: " + actual.estado()
                + (actual.tieneClaves() ? "  ·  claves generadas" : "  ·  sin claves"));
        lblDetalle.setText("Tipo: " + actual.tipo() + "  ·  Ámbito: " + actual.ambito()
                + "\nPeriodo: " + actual.periodo()
                + "\nEmpadronados: " + actual.empadronados()
                + " (" + actual.empadronadosDocentes() + " docentes, "
                + (actual.empadronados() - actual.empadronadosDocentes()) + " estudiantes)"
                + "\n" + actual.ponderacion()
                + "\nUmbral: se necesitan " + actual.k() + " de " + actual.n() + " custodios para abrir la urna"
                + (actual.descripcion() == null ? "" : "\n" + actual.descripcion()));
        lstOpciones.getItems().setAll(servicio.opciones(id));

        boolean editable = actual.estado() == EstadoEleccion.BORRADOR && !actual.tieneClaves();
        if (editable) {
            lblCustodios.setText("Custodios: selecciona " + actual.n() + " (Ctrl + clic)");
            lstCustodios.getItems().setAll(servicio.cuentasCustodio());
        } else {
            lblCustodios.setText("Custodios asignados");
            lstCustodios.getItems().setAll(servicio.custodiosAsignados(id));
        }
        lstCustodios.getSelectionModel().clearSelection();

        txtOpcion.setDisable(!editable);
        btnAgregarOpcion.setDisable(!editable);
        btnQuitarOpcion.setDisable(!editable);
        lstCustodios.setDisable(!editable);
        btnGenerar.setDisable(!editable);
        btnAbrir.setDisable(!(actual.estado() == EstadoEleccion.BORRADOR && actual.tieneClaves()));
        btnCerrar.setDisable(actual.estado() != EstadoEleccion.ABIERTA);
        btnEliminar.setDisable(actual.estado() != EstadoEleccion.BORRADOR);
        btnEscrutinio.setDisable(actual.estado() != EstadoEleccion.CERRADA && actual.estado() != EstadoEleccion.ESCRUTADA);
    }

    private void limpiarDetalle() {
        actual = null;
        lblTitulo.setText("No hay elecciones");
        lblEstado.setText("");
        lblDetalle.setText("Crea una con «Nueva elección».");
        lstOpciones.getItems().clear();
        lstCustodios.getItems().clear();
        for (Button b : List.of(btnAgregarOpcion, btnQuitarOpcion, btnGenerar, btnAbrir, btnCerrar, btnEliminar, btnEscrutinio)) b.setDisable(true);
        txtOpcion.setDisable(true);
    }

    private void refrescar() throws ServicioException {
        cargar(actual == null ? null : actual.id());
    }

    // --------------------------------------------------------- opciones
    @FXML
    private void onAgregarOpcion() {
        if (actual == null) return;
        ejecutar(() -> {
            servicio.agregarOpcion(actual.id(), txtOpcion.getText(), null);
            txtOpcion.clear();
            mostrar(actual.id());
            Vistas.exito(lblMensaje, "Opción agregada.");
        });
    }

    @FXML
    private void onQuitarOpcion() {
        Opcion o = lstOpciones.getSelectionModel().getSelectedItem();
        if (actual == null || o == null) { Vistas.error(lblMensaje, "Selecciona la opción que quieres quitar."); return; }
        ejecutar(() -> {
            servicio.eliminarOpcion(actual.id(), o.id());
            mostrar(actual.id());
            Vistas.exito(lblMensaje, "Opción quitada.");
        });
    }

    // ----------------------------------------------------------- claves
    @FXML
    private void onGenerar() {
        if (actual == null) return;
        List<CuentaCustodio> elegidos = List.copyOf(lstCustodios.getSelectionModel().getSelectedItems());
        if (elegidos.size() != actual.n()) {
            Vistas.error(lblMensaje, "Selecciona exactamente " + actual.n() + " custodios (Ctrl + clic).");
            return;
        }
        String nombres = elegidos.stream().map(CuentaCustodio::toString).collect(Collectors.joining("\n• ", "• ", ""));
        if (!Vistas.confirmar("Generar claves de la elección",
                "Se generará el par de claves RSA y la clave privada se repartirá en " + actual.n()
                        + " fragmentos (se necesitan " + actual.k() + " para abrir la urna):\n\n" + nombres
                        + "\n\nDespués ya no podrás cambiar las opciones. ¿Continuar?")) return;

        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle("Carpeta donde guardar los fragmentos (.uev)");
        File carpeta = dc.showDialog(lblMensaje.getScene().getWindow());
        if (carpeta == null) return;

        ejecutar(() -> {
            List<Path> archivos = servicio.generarClaves(actual.id(),
                    elegidos.stream().map(CuentaCustodio::cuentaId).toList(), carpeta.toPath());
            refrescar();
            Vistas.exito(lblMensaje, "Claves generadas. Ya puedes abrir la votación.");
            Vistas.informar("Fragmentos generados",
                    "Se crearon " + archivos.size() + " archivos en:\n" + carpeta.getAbsolutePath() + "\n\n"
                            + archivos.stream().map(p -> "• " + p.getFileName()).collect(Collectors.joining("\n"))
                            + "\n\nEntrega cada archivo a su custodio (por ejemplo, en su USB) y luego bórralo "
                            + "de esta computadora. Sin " + actual.k() + " de ellos nadie puede abrir la urna.");
        });
    }

    // ---------------------------------------------------------- estados
    @FXML
    private void onAbrir() {
        if (actual == null || !Vistas.confirmar("Abrir la votación",
                "Desde ahora los empadronados podrán votar en «" + actual.nombre() + "». ¿Abrir?")) return;
        ejecutar(() -> {
            servicio.abrir(actual.id());
            refrescar();
            Vistas.exito(lblMensaje, "Votación abierta.");
        });
    }

    @FXML
    private void onCerrar() {
        if (actual == null || !Vistas.confirmar("Cerrar la votación",
                "Nadie más podrá votar en «" + actual.nombre() + "». Esta acción no se puede deshacer. ¿Cerrar?")) return;
        ejecutar(() -> {
            servicio.cerrar(actual.id());
            refrescar();
            Vistas.exito(lblMensaje, "Votación cerrada. El siguiente paso es el escrutinio: pulsa «Ir al escrutinio».");
        });
    }

    @FXML
    private void onEliminar() {
        if (actual == null) return;
        Eleccion e = actual;
        if (!Vistas.confirmar("Eliminar elección",
                "Se eliminará «" + e.nombre() + "» con sus opciones, su padrón (" + e.empadronados()
                        + " empadronados) y sus custodios. Esta acción no se puede deshacer. ¿Eliminar?")) return;
        ejecutar(() -> {
            boolean teniaFragmentos = servicio.eliminar(e.id());
            actual = null;
            cargar(null);
            Vistas.exito(lblMensaje, "Elección eliminada.");
            if (teniaFragmentos) {
                Vistas.informar("Borra los fragmentos",
                        "Esta elección ya tenía claves. Borra también sus archivos fragmento_E" + e.id()
                                + "_*.uev: ya no sirven para nada.");
            }
        });
    }

    // ------------------------------------------------------- navegación
    @FXML
    private void onEscrutinio() {
        if (actual == null) return;
        Contexto.seleccionarEleccion(actual.id());
        Navegador.ir(Navegador.ESCRUTINIO);
    }

    @FXML
    private void onRoles() { Navegador.ir(Navegador.ROLES); }

    @FXML
    private void onNueva() { Navegador.ir(Navegador.NUEVA_ELECCION); }

    @FXML
    private void onActualizar() { ejecutar(this::refrescar); }

    @FXML
    private void onVolver() { Navegador.ir(Navegador.INICIO); }

    @FXML
    private void onTablon() { Navegador.ir(Navegador.TABLON); }

    @FXML
    private void onCerrarSesion() {
        Servicios.AUTH.cerrarSesion();
        Navegador.ir(Navegador.LOGIN);
    }

    @FXML
    private void onSalir() {
        if (!Vistas.confirmar("Salir", "Se cerrará tu sesión y la aplicación. ¿Salir?")) return;
        Servicios.AUTH.cerrarSesion();
        Platform.exit();
    }

    @FXML
    private void onAcercaDe() {
        Vistas.informar("Acerca de",
                "Urna Electrónica Verificable v1.0\n"
                        + "Ingeniería de Software · CIB02 · UNI-FIEE · 2026-II\n\n"
                        + "Rios Santiago, Ordoñez Huaringa, Yaulilahua Llancari\n\n"
                        + "Atajos: Ctrl+N nueva elección · F5 actualizar · Ctrl+E escrutinio · "
                        + "Ctrl+R roles · Ctrl+T tablón · Ctrl+L cerrar sesión");
    }

    private void ejecutar(Accion a) {
        try {
            a.ejecutar();
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {   // sesión expirada o sin rol
            Navegador.ir(Navegador.LOGIN);
        }
    }
}
