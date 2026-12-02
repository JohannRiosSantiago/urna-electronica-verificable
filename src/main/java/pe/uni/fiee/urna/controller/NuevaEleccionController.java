package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import pe.uni.fiee.urna.model.Estamento;
import pe.uni.fiee.urna.model.Facultad;
import pe.uni.fiee.urna.model.NuevaEleccion;
import pe.uni.fiee.urna.model.TipoEleccion;
import pe.uni.fiee.urna.service.AccesoDenegadoException;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Contexto;
import pe.uni.fiee.urna.util.Navegador;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.Set;

/** Formulario de creación de una elección (módulo M2). */
public class NuevaEleccionController {
    /** Opción "toda la UNI" del combo de facultades. */
    private static final Facultad TODA_LA_UNI = new Facultad(0, "UNI", "toda la universidad");

    @FXML private ComboBox<TipoEleccion> cmbTipo;
    @FXML private TextField txtNombre;
    @FXML private TextArea txtDescripcion;
    @FXML private ComboBox<Facultad> cmbFacultad;
    @FXML private CheckBox chkDocentes;
    @FXML private CheckBox chkPregrado;
    @FXML private CheckBox chkPosgrado;
    @FXML private CheckBox chkPonderado;
    @FXML private ComboBox<Integer> cmbPesoDocentes;
    @FXML private ComboBox<Integer> cmbPesoEstudiantes;
    @FXML private Label lblPadron;
    @FXML private DatePicker dpInicio;
    @FXML private TextField txtHoraInicio;
    @FXML private DatePicker dpFin;
    @FXML private TextField txtHoraFin;
    @FXML private ComboBox<Integer> cmbK;
    @FXML private ComboBox<Integer> cmbN;
    @FXML private CheckBox chkBlanco;
    @FXML private Label lblMensaje;

    @FXML
    private void initialize() {
        cmbTipo.getItems().setAll(TipoEleccion.values());
        for (int i = 1; i <= 9; i++) {
            cmbPesoDocentes.getItems().add(i);
            cmbPesoEstudiantes.getItems().add(i);
        }
        for (int i = 2; i <= 5; i++) {
            cmbK.getItems().add(i);
            cmbN.getItems().add(i);
        }
        cmbK.setValue(2);
        cmbN.setValue(3);
        LocalDate dia = LocalDate.now().plusDays(7);
        dpInicio.setValue(dia);
        dpFin.setValue(dia);
        txtHoraInicio.setText("08:00");
        txtHoraFin.setText("17:00");
        chkBlanco.setSelected(true);
        try {
            cmbFacultad.getItems().add(TODA_LA_UNI);
            cmbFacultad.getItems().addAll(Servicios.ELECCIONES.facultades());
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            Navegador.ir(Navegador.LOGIN);
            return;
        }
        cmbTipo.setValue(TipoEleccion.RECTOR);
        onTipo();
    }

    /** Al elegir un tipo se aplica su plantilla (se puede ajustar después). */
    @FXML
    private void onTipo() {
        TipoEleccion t = cmbTipo.getValue();
        if (t == null || t == TipoEleccion.OTRA) { onPonderado(); return; }
        Set<Estamento> e = t.estamentos();
        chkDocentes.setSelected(e.contains(Estamento.DOCENTE));
        chkPregrado.setSelected(e.contains(Estamento.PREGRADO));
        chkPosgrado.setSelected(e.contains(Estamento.POSGRADO));
        if (!t.porFacultad()) cmbFacultad.setValue(TODA_LA_UNI);
        else if (TODA_LA_UNI.equals(cmbFacultad.getValue())) cmbFacultad.setValue(null);
        chkPonderado.setSelected(t.ponderado());
        cmbPesoDocentes.setValue(TipoEleccion.PESO_LEY_DOCENTES);
        cmbPesoEstudiantes.setValue(TipoEleccion.PESO_LEY_ESTUDIANTES);
        onPonderado();
        lblPadron.setText(t.porFacultad() ? "Elige la facultad." : "");
    }

    @FXML
    private void onPonderado() {
        boolean p = chkPonderado.isSelected();
        cmbPesoDocentes.setDisable(!p);
        cmbPesoEstudiantes.setDisable(!p);
    }

    @FXML
    private void onVerPadron() {
        try {
            int[] c = Servicios.ELECCIONES.contarPadron(estamentos(), facultadId());
            lblPadron.setText("Votarían " + (c[0] + c[1]) + " personas: " + c[0] + " docentes y " + c[1] + " estudiantes.");
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            Navegador.ir(Navegador.LOGIN);
        }
    }

    @FXML
    private void onCrear() {
        try {
            TipoEleccion tipo = cmbTipo.getValue();
            if (tipo != null && tipo.porFacultad() && facultadId() == null)
                throw new ServicioException("Elige la facultad.");
            boolean pond = chkPonderado.isSelected();
            Integer k = cmbK.getValue(), n = cmbN.getValue();
            NuevaEleccion d = new NuevaEleccion(txtNombre.getText(), txtDescripcion.getText(),
                    fecha(dpInicio.getValue(), txtHoraInicio.getText()), fecha(dpFin.getValue(), txtHoraFin.getText()),
                    k == null ? 0 : k, n == null ? 0 : n, tipo, facultadId(), estamentos(),
                    pond ? cmbPesoDocentes.getValue() : null, pond ? cmbPesoEstudiantes.getValue() : null,
                    chkBlanco.isSelected());
            int id = Servicios.ELECCIONES.crear(d);
            Contexto.seleccionarEleccion(id);
            Navegador.ir(Navegador.ADMIN);
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            Navegador.ir(Navegador.LOGIN);
        }
    }

    private Set<Estamento> estamentos() {
        Set<Estamento> est = EnumSet.noneOf(Estamento.class);
        if (chkDocentes.isSelected()) est.add(Estamento.DOCENTE);
        if (chkPregrado.isSelected()) est.add(Estamento.PREGRADO);
        if (chkPosgrado.isSelected()) est.add(Estamento.POSGRADO);
        return est;
    }

    private Integer facultadId() {
        Facultad f = cmbFacultad.getValue();
        return f == null || f.id() == TODA_LA_UNI.id() ? null : f.id();
    }

    private static LocalDateTime fecha(LocalDate dia, String hora) throws ServicioException {
        if (dia == null) throw new ServicioException("Elige la fecha en el calendario.");
        try {
            return LocalDateTime.of(dia, LocalTime.parse(hora == null ? "" : hora.trim()));
        } catch (DateTimeParseException e) {
            throw new ServicioException("Escribe la hora en formato 24 h, por ejemplo 08:00 o 17:30.");
        }
    }

    @FXML
    private void onCancelar() { Navegador.ir(Navegador.ADMIN); }
}
