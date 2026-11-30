package pe.uni.fiee.urna.util;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

/** Cambia la vista (FXML) mostrada en la ventana principal. */
public final class Navegador {
    public static final String LOGIN = "login.fxml";
    public static final String REGISTRO = "registro.fxml";
    public static final String VERIFICAR_TOTP = "verificar_totp.fxml";
    public static final String ACTIVAR_TOTP = "activar_totp.fxml";
    public static final String INICIO = "inicio.fxml";

    private static final String RUTA = "/pe/uni/fiee/urna/view/";
    private static Stage stage;

    private Navegador() { }

    public static void iniciar(Stage s) { stage = s; }

    public static void ir(String vista) {
        URL url = Navegador.class.getResource(RUTA + vista);
        if (url == null) throw new IllegalStateException("No existe la vista " + vista);
        try {
            Parent raiz = FXMLLoader.load(url);
            Scene escena = stage.getScene();
            if (escena == null) {
                escena = new Scene(raiz, 560, 520);
                URL css = Navegador.class.getResource(RUTA + "estilos.css");
                if (css != null) escena.getStylesheets().add(css.toExternalForm());
                stage.setScene(escena);
            } else {
                escena.setRoot(raiz);
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar la vista " + vista, e);
        }
    }
}
