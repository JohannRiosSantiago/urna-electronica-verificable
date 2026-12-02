package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import pe.uni.fiee.urna.model.Comprobante;
import pe.uni.fiee.urna.model.EleccionVotante;
import pe.uni.fiee.urna.model.Opcion;
import pe.uni.fiee.urna.service.AccesoDenegadoException;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Contexto;
import pe.uni.fiee.urna.util.Navegador;

import java.util.List;

/** Papeleta electrónica (módulo M3). */
public class PapeletaController {
    @FXML private Label lblEleccion;
    @FXML private Label lblInfo;
    @FXML private VBox boxOpciones;
    @FXML private Button btnVotar;
    @FXML private Label lblMensaje;

    private final ToggleGroup grupo = new ToggleGroup();
    private EleccionVotante eleccion;

    @FXML
    private void initialize() {
        Integer id = Contexto.getEleccionAVotar();
        try {
            if (id == null) throw new ServicioException("Elige primero una elección.");
            eleccion = Servicios.VOTOS.miEleccion(id);
            lblEleccion.setText(eleccion.nombre());
            List<Opcion> opciones = Servicios.VOTOS.abrirPapeleta(id);   // emite la credencial
            lblInfo.setText("Marca UNA opción. Tu voto se cifra en esta computadora y no queda asociado a tu nombre."
                    + (eleccion.ponderada() ? "\nElección ponderada: tu voto se cuenta como " + eleccion.grupo() + "." : ""));
            for (Opcion o : opciones) {
                RadioButton rb = new RadioButton(o.toString());
                rb.setToggleGroup(grupo);
                rb.setUserData(o);
                rb.getStyleClass().add("opcion-papeleta");
                boxOpciones.getChildren().add(rb);
            }
        } catch (ServicioException e) {
            btnVotar.setDisable(true);
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            javafx.application.Platform.runLater(() -> Navegador.ir(Navegador.LOGIN));
        }
    }

    @FXML
    private void onVotar() {
        Toggle t = grupo.getSelectedToggle();
        if (t == null) { Vistas.error(lblMensaje, "Marca una opción antes de votar."); return; }
        Opcion o = (Opcion) t.getUserData();
        if (!Vistas.confirmar("Confirma tu voto",
                "Vas a votar por:\n\n    " + o + "\n\nen «" + eleccion.nombre() + "».\n\n"
                        + "Una vez emitido no se puede cambiar. ¿Confirmas?")) return;
        try {
            btnVotar.setDisable(true);
            Comprobante c = Servicios.VOTOS.votar(eleccion.eleccionId(), o);
            Contexto.setComprobante(c);
            Navegador.ir(Navegador.COMPROBANTE);
        } catch (ServicioException e) {
            btnVotar.setDisable(false);
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            Navegador.ir(Navegador.LOGIN);
        }
    }

    @FXML
    private void onCancelar() {
        if (eleccion != null) Servicios.VOTOS.olvidar(eleccion.eleccionId());
        Navegador.ir(Navegador.MIS_ELECCIONES);
    }
}
