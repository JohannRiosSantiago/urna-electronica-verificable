package pe.uni.fiee.urna.controller;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.FileChooser;
import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.model.Eleccion;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.FilaResultado;
import pe.uni.fiee.urna.model.FragmentoCargado;
import pe.uni.fiee.urna.model.ResultadoEscrutinio;
import pe.uni.fiee.urna.model.Rol;
import pe.uni.fiee.urna.service.AccesoDenegadoException;
import pe.uni.fiee.urna.service.EscrutinioService;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Contexto;
import pe.uni.fiee.urna.util.Navegador;
import pe.uni.fiee.urna.util.Sesion;

import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Pantalla de escrutinio (módulo M4). Los custodios cargan sus archivos .uev; con k de
 * ellos se abre la urna, se cuentan los votos y se publican los resultados.
 * Los fragmentos solo viven en memoria mientras la pantalla está abierta.
 */
public class EscrutinioController {
    @FXML private ListView<Eleccion> lstElecciones;
    @FXML private Label lblTitulo;
    @FXML private Label lblEstado;
    @FXML private Label lblDetalle;
    @FXML private Label lblFragmentos;
    @FXML private ListView<FragmentoCargado> lstFragmentos;
    @FXML private Button btnCargar;
    @FXML private Button btnQuitar;
    @FXML private Button btnEscrutar;
    @FXML private TableView<FilaResultado> tblResultados;
    @FXML private TableColumn<FilaResultado, String> colOpcion;
    @FXML private TableColumn<FilaResultado, String> colDocentes;
    @FXML private TableColumn<FilaResultado, String> colEstudiantes;
    @FXML private TableColumn<FilaResultado, String> colVotos;
    @FXML private TableColumn<FilaResultado, String> colPorcentaje;
    @FXML private Label lblVeredicto;
    @FXML private Label lblResumen;
    @FXML private Label lblMensaje;

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final EscrutinioService servicio = Servicios.ESCRUTINIO;
    private final List<FragmentoCargado> fragmentos = new ArrayList<>();
    private Eleccion actual;

    private interface Accion { void ejecutar() throws ServicioException; }

    @FXML
    private void initialize() {
        columna(colOpcion, FilaResultado::opcionTexto);
        columna(colDocentes, f -> f.votosDocentes() == null ? "—" : String.valueOf(f.votosDocentes()));
        columna(colEstudiantes, f -> f.votosEstudiantes() == null ? "—" : String.valueOf(f.votosEstudiantes()));
        columna(colVotos, f -> String.valueOf(f.votos()));
        columna(colPorcentaje, FilaResultado::porcentajeTexto);
        lstElecciones.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> {
            lblMensaje.setText("");
            olvidarFragmentos();              // los fragmentos de una elección no pasan a otra
            if (ahora != null) ejecutar(() -> mostrar(ahora.id()));
        });
        ejecutar(() -> cargar(Contexto.tomarEleccionSeleccionada()));
    }

    private static void columna(TableColumn<FilaResultado, String> c, Function<FilaResultado, String> valor) {
        c.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(valor.apply(d.getValue())));
    }

    // ---------------------------------------------------------------- carga
    private void cargar(Integer seleccionar) throws ServicioException {
        List<Eleccion> lista = servicio.elecciones();
        lstElecciones.getSelectionModel().clearSelection();
        lstElecciones.getItems().setAll(lista);
        Eleccion elegir = lista.stream()
                .filter(e -> seleccionar != null && e.id() == seleccionar)
                .findFirst().orElse(lista.isEmpty() ? null : lista.get(0));
        if (elegir != null) lstElecciones.getSelectionModel().select(elegir);
        else limpiar();
    }

    private void mostrar(int id) throws ServicioException {
        actual = servicio.buscar(id);
        lblTitulo.setText(actual.nombre());
        lblEstado.setText("Estado: " + actual.estado());
        lblDetalle.setText("Tipo: " + actual.tipo() + "  ·  Ámbito: " + actual.ambito()
                + "\n" + actual.ponderacion()
                + "\nEmpadronados: " + actual.empadronados()
                + "\nUmbral: se necesitan " + actual.k() + " de " + actual.n() + " fragmentos");
        boolean ponderada = actual.ponderada();
        colDocentes.setVisible(ponderada);
        colEstudiantes.setVisible(ponderada);
        colPorcentaje.setText(ponderada ? "% ponderado" : "% válidos");

        if (actual.estado() == EstadoEleccion.ESCRUTADA) {
            mostrarResultado(servicio.resultado(id));
        } else {
            tblResultados.getItems().clear();
            lblVeredicto.setText("");
            lblResumen.setText("Aún sin escrutar. Carga los fragmentos de los custodios.");
        }
        actualizarControles();
    }

    private void mostrarResultado(ResultadoEscrutinio r) {
        tblResultados.getItems().setAll(r.filas());
        lblVeredicto.setText(r.veredicto());
        lblResumen.setText("Escrutinio del " + F.format(r.fecha())
                + "\nVotos emitidos: " + r.totalVotos() + "  ·  en blanco: " + r.votosBlanco()
                + "  ·  rechazados: " + r.votosRechazados() + "  ·  válidos: " + r.votosValidos()
                + "\nCadena del tablón: " + (r.cadenaValida() ? "íntegra ✔" : "ALTERADA ✘")
                + (r.hashUltimoBloque() == null ? "" : "\nHash del último bloque: " + CadenaVotos.hex(r.hashUltimoBloque()))
                + "\nCustodios que abrieron la urna: " + String.join(", ", r.custodios()));
    }

    private void actualizarControles() {
        boolean cerrada = actual != null && actual.estado() == EstadoEleccion.CERRADA;
        int k = actual == null ? 0 : actual.k();
        lstFragmentos.getItems().setAll(fragmentos);
        lblFragmentos.setText(cerrada
                ? "Fragmentos cargados: " + fragmentos.size() + " de " + k + " necesarios"
                : "La elección ya fue escrutada.");
        btnCargar.setDisable(!cerrada);
        btnQuitar.setDisable(!cerrada || fragmentos.isEmpty());
        lstFragmentos.setDisable(!cerrada);
        btnEscrutar.setDisable(!cerrada || fragmentos.size() < k);
    }

    private void limpiar() {
        actual = null;
        lblTitulo.setText("No hay elecciones para escrutar");
        lblEstado.setText("");
        lblDetalle.setText("Aquí aparecen las elecciones CERRADAS (para escrutar) y las ESCRUTADAS (para ver sus resultados).");
        tblResultados.getItems().clear();
        lblVeredicto.setText("");
        lblResumen.setText("");
        lstFragmentos.getItems().clear();
        for (Button b : List.of(btnCargar, btnQuitar, btnEscrutar)) b.setDisable(true);
    }

    // ----------------------------------------------------------- fragmentos
    @FXML
    private void onCargar() {
        if (actual == null) return;
        FileChooser fc = new FileChooser();
        fc.setTitle("Fragmentos de los custodios (.uev)");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fragmento de la urna (*.uev)", "*.uev"));
        List<File> archivos = fc.showOpenMultipleDialog(lblMensaje.getScene().getWindow());
        if (archivos == null || archivos.isEmpty()) return;
        List<String> errores = new ArrayList<>();
        for (File f : archivos) {
            try {
                fragmentos.add(servicio.cargarFragmento(actual.id(), f.toPath(), fragmentos));
            } catch (ServicioException e) {
                errores.add(e.getMessage());
            } catch (AccesoDenegadoException e) {
                Navegador.ir(Navegador.LOGIN);
                return;
            }
        }
        actualizarControles();
        if (!errores.isEmpty()) Vistas.error(lblMensaje, String.join("\n", errores));
        else Vistas.exito(lblMensaje, fragmentos.size() >= actual.k()
                ? "Fragmentos suficientes. Ya se puede abrir la urna."
                : "Fragmento válido. Faltan " + (actual.k() - fragmentos.size()) + ".");
    }

    @FXML
    private void onQuitar() {
        FragmentoCargado f = lstFragmentos.getSelectionModel().getSelectedItem();
        if (f == null) { Vistas.error(lblMensaje, "Selecciona el fragmento que quieres quitar."); return; }
        fragmentos.remove(f);
        actualizarControles();
        lblMensaje.setText("");
    }

    private void olvidarFragmentos() {
        fragmentos.clear();
        if (lstFragmentos != null) lstFragmentos.getItems().clear();
    }

    // ----------------------------------------------------------- escrutinio
    @FXML
    private void onEscrutar() {
        if (actual == null || !Vistas.confirmar("Abrir la urna y contar votos",
                "Se reconstruirá la clave con " + fragmentos.size() + " fragmentos, se verificará la cadena del "
                        + "tablón y se contarán los votos de «" + actual.nombre() + "».\n\n"
                        + "Los resultados quedan publicados y la elección pasa a ESCRUTADA. "
                        + "Esto no se puede deshacer. ¿Continuar?")) return;
        int id = actual.id();
        ejecutar(() -> {
            try {
                ResultadoEscrutinio r = servicio.escrutar(id, List.copyOf(fragmentos));
                olvidarFragmentos();
                cargar(id);
                mostrarResultado(r);
                Vistas.exito(lblMensaje, "Escrutinio completado. Ya pueden borrarse los archivos .uev de esta elección.");
            } finally {
                olvidarFragmentos();
                actualizarControles();
            }
        });
    }

    // ----------------------------------------------------------- navegación
    @FXML
    private void onActualizar() { ejecutar(() -> cargar(actual == null ? null : actual.id())); }

    @FXML
    private void onVolver() {
        olvidarFragmentos();
        Navegador.ir(Sesion.tieneRol(Rol.ADMINISTRADOR) ? Navegador.ADMIN : Navegador.INICIO);
    }

    private void ejecutar(Accion a) {
        try {
            a.ejecutar();
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            olvidarFragmentos();
            Navegador.ir(Navegador.LOGIN);
        }
    }
}
