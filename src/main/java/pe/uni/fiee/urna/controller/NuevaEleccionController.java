package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import pe.uni.fiee.urna.model.Estamento;
import pe.uni.fiee.urna.model.NuevaEleccion;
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
    @FXML private TextField txtNombre;
    @FXML private TextArea txtDescripcion;
    @FXML private DatePicker dpInicio;
    @FXML private TextField txtHoraInicio;
    @FXML private DatePicker dpFin;
    @FXML private TextField txtHoraFin;
    @FXML private ComboBox<Integer> cmbK;
    @FXML private ComboBox<Integer> cmbN;
    @FXML private CheckBox chkDocentes;
    @FXML private CheckBox chkPregrado;
    @FXML private CheckBox chkPosgrado;
    @FXML private CheckBox chkBlanco;
    @FXML private Label lblMensaje;

    @FXML
    private void initialize() {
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
    }

    @FXML
    private void onCrear() {
        try {
            Set<Estamento> est = EnumSet.noneOf(Estamento.class);
            if (chkDocentes.isSelected()) est.add(Estamento.DOCENTE);
            if (chkPregrado.isSelected()) est.add(Estamento.PREGRADO);
            if (chkPosgrado.isSelected()) est.add(Estamento.POSGRADO);
            Integer k = cmbK.getValue(), n = cmbN.getValue();
            NuevaEleccion d = new NuevaEleccion(txtNombre.getText(), txtDescripcion.getText(),
                    fecha(dpInicio.getValue(), txtHoraInicio.getText()), fecha(dpFin.getValue(), txtHoraFin.getText()),
                    k == null ? 0 : k, n == null ? 0 : n, est, chkBlanco.isSelected());
            int id = Servicios.ELECCIONES.crear(d);
            Contexto.seleccionarEleccion(id);
            Navegador.ir(Navegador.ADMIN);
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            Navegador.ir(Navegador.LOGIN);
        }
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
