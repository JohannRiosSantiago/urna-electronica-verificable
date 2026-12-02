package pe.uni.fiee.urna.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import pe.uni.fiee.urna.model.EleccionVotante;
import pe.uni.fiee.urna.service.AccesoDenegadoException;
import pe.uni.fiee.urna.service.ServicioException;
import pe.uni.fiee.urna.service.Servicios;
import pe.uni.fiee.urna.util.Contexto;
import pe.uni.fiee.urna.util.Navegador;

import java.util.List;

/** Elecciones en las que el votante está empadronado (módulo M3). */
public class MisEleccionesController {
    @FXML private ListView<EleccionVotante> lstElecciones;
    @FXML private Label lblDetalle;
    @FXML private Button btnPapeleta;
    @FXML private Label lblMensaje;

    @FXML
    private void initialize() {
        btnPapeleta.setDisable(true);
        lstElecciones.getSelectionModel().selectedItemProperty().addListener((obs, antes, e) -> mostrar(e));
        try {
            List<EleccionVotante> lista = Servicios.VOTOS.misElecciones();
            lstElecciones.getItems().setAll(lista);
            if (lista.isEmpty()) lblDetalle.setText("Por ahora no hay votaciones abiertas en las que estés empadronado.");
            else lstElecciones.getSelectionModel().select(lista.get(0));
        } catch (ServicioException e) {
            Vistas.error(lblMensaje, e);
        } catch (AccesoDenegadoException e) {
            javafx.application.Platform.runLater(() -> Navegador.ir(Navegador.LOGIN));
        }
    }

    private void mostrar(EleccionVotante e) {
        lblMensaje.setText("");
        if (e == null) { btnPapeleta.setDisable(true); return; }
        String amb = e.facultadSigla() == null ? "Toda la UNI" : "Facultad " + e.facultadSigla();
        lblDetalle.setText(e.nombre() + "\n" + e.tipo() + "  ·  " + amb + "\nPeriodo: " + e.periodo()
                + "\nVotas como: " + e.grupo() + (e.ponderada() ? "  (voto ponderado)" : "")
                + "\nSituación: " + e.situacion());
        btnPapeleta.setDisable(!e.puedeVotar());
    }

    @FXML
    private void onPapeleta() {
        EleccionVotante e = lstElecciones.getSelectionModel().getSelectedItem();
        if (e == null || !e.puedeVotar()) return;
        Contexto.setEleccionAVotar(e.eleccionId());
        Navegador.ir(Navegador.PAPELETA);
    }

    @FXML
    private void onVolver() { Navegador.ir(Navegador.INICIO); }
}
