package pe.uni.fiee.urna.controller;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import pe.uni.fiee.urna.crypto.CadenaVotos;
import pe.uni.fiee.urna.model.EleccionPublica;
import pe.uni.fiee.urna.model.EstadoEleccion;
import pe.uni.fiee.urna.model.FilaResultado;
import pe.uni.fiee.urna.model.UbicacionVoto;
import pe.uni.fiee.urna.model.VerificacionCadena;
import pe.uni.fiee.urna.service.Escrutador;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.service.TablonService;
import pe.uni.fiee.urna.util.Contexto;
import pe.uni.fiee.urna.util.Navegador;
import pe.uni.fiee.urna.util.Sesion;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Tablón público (módulo M5). No pide iniciar sesión: cualquiera puede buscar su código
 * de seguimiento, recorrer los bloques, verificar la cadena y ver los resultados publicados.
 */
public class TablonController {
    @FXML private TextField txtCodigo;
    @FXML private Label lblBusqueda;
    @FXML private ComboBox<EleccionPublica> cmbEleccion;
    @FXML private Label lblEleccion;
    @FXML private Label lblVerificacion;
    @FXML private TableView<CadenaVotos.Bloque> tblBloques;
    @FXML private TableColumn<CadenaVotos.Bloque, String> colSecuencia;
    @FXML private TableColumn<CadenaVotos.Bloque, String> colCodigo;
    @FXML private TableColumn<CadenaVotos.Bloque, String> colGrupo;
    @FXML private TableColumn<CadenaVotos.Bloque, String> colAnterior;
    @FXML private TableColumn<CadenaVotos.Bloque, String> colHash;
    @FXML private TableView<FilaResultado> tblResultados;
    @FXML private TableColumn<FilaResultado, String> colOpcion;
    @FXML private TableColumn<FilaResultado, String> colDocentes;
    @FXML private TableColumn<FilaResultado, String> colEstudiantes;
    @FXML private TableColumn<FilaResultado, String> colVotos;
    @FXML private TableColumn<FilaResultado, String> colPorcentaje;
    @FXML private Label lblVeredicto;

    private final TablonService servicio = Servicios.TABLON;

    private interface Accion { void ejecutar() throws ServicioException; }

    @FXML
    private void initialize() {
        columna(colSecuencia, b -> String.valueOf(b.secuencia()));
        columna(colCodigo, b -> CadenaVotos.legible(b.codigo()));
        columna(colGrupo, b -> b.grupo() == null ? "—" : b.grupo());
        columna(colAnterior, b -> corto(b.hashAnterior()));
        columna(colHash, b -> corto(b.hashBloque()));
        columna(colOpcion, FilaResultado::opcionTexto);
        columna(colDocentes, f -> f.votosDocentes() == null ? "—" : String.valueOf(f.votosDocentes()));
        columna(colEstudiantes, f -> f.votosEstudiantes() == null ? "—" : String.valueOf(f.votosEstudiantes()));
        columna(colVotos, f -> String.valueOf(f.votos()));
        columna(colPorcentaje, FilaResultado::porcentajeTexto);

        ejecutar(() -> cmbEleccion.getItems().setAll(servicio.elecciones()));
        String codigo = Contexto.tomarCodigoABuscar();
        if (codigo != null) {
            txtCodigo.setText(CadenaVotos.legible(CadenaVotos.normalizar(codigo)));
            onBuscar();
        } else if (!cmbEleccion.getItems().isEmpty()) {
            cmbEleccion.setValue(cmbEleccion.getItems().get(0));   // dispara onEleccion
        }
    }

    private static <T> void columna(TableColumn<T, String> c, Function<T, String> valor) {
        c.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(valor.apply(d.getValue())));
    }

    /** Primeros y últimos caracteres del hash, para que quepa en la tabla. */
    private static String corto(byte[] h) {
        String x = CadenaVotos.hex(h);
        return x.substring(0, 10) + "…" + x.substring(x.length() - 6);
    }

    // ------------------------------------------------------------ mi voto
    @FXML
    private void onBuscar() {
        ejecutar(() -> {
            Optional<UbicacionVoto> u = servicio.buscar(txtCodigo.getText());
            if (u.isEmpty()) {
                Vistas.error(lblBusqueda, "Ese código no está en el tablón. Revisa que esté bien escrito.");
                return;
            }
            UbicacionVoto v = u.get();
            cmbEleccion.getItems().stream().filter(e -> e.id() == v.eleccionId()).findFirst()
                    .ifPresent(cmbEleccion::setValue);
            mostrarEleccion();
            int fila = v.secuencia() - 1;
            if (fila < tblBloques.getItems().size()) {
                tblBloques.getSelectionModel().select(tblBloques.getItems().get(fila));
                tblBloques.scrollTo(fila);
            }
            VerificacionCadena ver = servicio.verificar(v.eleccionId());
            mostrarVerificacion(ver);
            boolean enCadenaValida = ver.primerBloqueInvalido() == null || ver.primerBloqueInvalido() > v.secuencia();
            String texto = "✔ Tu voto está en el tablón de «" + v.eleccion() + "», bloque n.º " + v.secuencia() + ".\n"
                    + "Hash del bloque: " + CadenaVotos.hex(v.hashBloque()) + "\n"
                    + (enCadenaValida ? "La cadena hasta tu bloque está íntegra: nadie lo modificó ni lo quitó."
                                      : "⚠ La cadena está rota antes de tu bloque. Avisa al comité electoral.");
            if (enCadenaValida) Vistas.exito(lblBusqueda, texto); else Vistas.error(lblBusqueda, texto);
        });
    }

    // ----------------------------------------------------------- elección
    @FXML
    private void onEleccion() {
        lblVerificacion.setText("");
        ejecutar(this::mostrarEleccion);
    }

    private void mostrarEleccion() throws ServicioException {
        EleccionPublica e = cmbEleccion.getValue();
        if (e == null) return;
        lblEleccion.setText("Estado: " + e.estado() + "  ·  Tipo: " + e.tipo()
                + (e.facultadSigla() == null ? "" : "  ·  Facultad " + e.facultadSigla())
                + "  ·  Bloques en el tablón: " + e.totalBloques()
                + (e.ponderada() ? "\nVoto ponderado: el grupo (DOCENTE/ESTUDIANTE) de cada bloque es público; la identidad no." : ""));
        tblBloques.getItems().setAll(servicio.bloques(e.id()));
        boolean escrutada = e.estado() == EstadoEleccion.ESCRUTADA;
        colGrupo.setVisible(e.ponderada());
        colDocentes.setVisible(e.ponderada());
        colEstudiantes.setVisible(e.ponderada());
        colPorcentaje.setText(e.ponderada() ? "% ponderado" : "% válidos");
        if (escrutada) {
            List<FilaResultado> filas = servicio.resultados(e.id());
            tblResultados.getItems().setAll(filas);
            int validos = filas.stream().filter(f -> !f.votoBlanco()).mapToInt(FilaResultado::votos).sum();
            lblVeredicto.setText(Escrutador.veredicto(e.tipo(), filas, validos));
        } else {
            tblResultados.getItems().clear();
            lblVeredicto.setText(e.estado() == EstadoEleccion.ABIERTA
                    ? "Votación en curso: los resultados se publican después del escrutinio."
                    : "Votación cerrada: falta el escrutinio de los custodios.");
        }
    }

    @FXML
    private void onVerificar() {
        EleccionPublica e = cmbEleccion.getValue();
        if (e == null) return;
        ejecutar(() -> mostrarVerificacion(servicio.verificar(e.id())));
    }

    private void mostrarVerificacion(VerificacionCadena v) {
        StringBuilder sb = new StringBuilder();
        if (v.primerBloqueInvalido() == null) {
            sb.append("✔ Cadena íntegra: se recalcularon los ").append(v.totalBloques())
              .append(" bloques y cada uno apunta al hash del anterior.");
        } else {
            sb.append("✘ Cadena ALTERADA: falla el bloque n.º ").append(v.primerBloqueInvalido())
              .append(". Algún voto se modificó, se borró o se reordenó.");
        }
        if (v.coincideConEscrutinio() != null) {
            sb.append(v.coincideConEscrutinio()
                    ? "\n✔ El tablón coincide con lo que contaron los custodios en el escrutinio."
                    : "\n✘ El tablón NO coincide con el escrutinio"
                      + (v.bloquesDespuesDelEscrutinio() > 0
                         ? " (" + v.bloquesDespuesDelEscrutinio() + " bloques agregados después)." : "."));
        }
        if (v.hashUltimo() != null) sb.append("\nHash del último bloque: ").append(CadenaVotos.hex(v.hashUltimo()));
        if (v.integra()) Vistas.exito(lblVerificacion, sb.toString());
        else Vistas.error(lblVerificacion, sb.toString());
    }

    // --------------------------------------------------------- navegación
    @FXML
    private void onVolver() {
        Navegador.ir(Sesion.actual().isPresent() ? Navegador.INICIO : Navegador.LOGIN);
    }

    private void ejecutar(Accion a) {
        try {
            a.ejecutar();
        } catch (ServicioException e) {
            Vistas.error(lblBusqueda, e);
        }
    }
}
