package pe.uni.fiee.urna.util;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.Map;

/** Cambia la vista (FXML) mostrada en la ventana principal y ajusta su tamaño. */
public final class Navegador {
    public static final String LOGIN = "login.fxml";
    public static final String REGISTRO = "registro.fxml";
    public static final String VERIFICAR_TOTP = "verificar_totp.fxml";
    public static final String ACTIVAR_TOTP = "activar_totp.fxml";
    public static final String INICIO = "inicio.fxml";
    public static final String ADMIN = "admin.fxml";
    public static final String NUEVA_ELECCION = "nueva_eleccion.fxml";
    public static final String MIS_ELECCIONES = "mis_elecciones.fxml";
    public static final String PAPELETA = "papeleta.fxml";
    public static final String COMPROBANTE = "comprobante.fxml";
    public static final String ESCRUTINIO = "escrutinio.fxml";
    public static final String TABLON = "tablon.fxml";
    public static final String ROLES = "roles.fxml";

    private static final String RUTA = "/pe/uni/fiee/urna/view/";
    private static final double[] TAM_NORMAL = {580, 600};
    private static final Map<String, double[]> TAMANOS = Map.of(
            ADMIN, new double[]{1040, 720},
            NUEVA_ELECCION, new double[]{660, 800},
            MIS_ELECCIONES, new double[]{760, 600},
            PAPELETA, new double[]{640, 720},
            COMPROBANTE, new double[]{640, 640},
            ESCRUTINIO, new double[]{1100, 760},
            TABLON, new double[]{1100, 780},
            ROLES, new double[]{980, 640});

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
                escena = new Scene(raiz, TAM_NORMAL[0], TAM_NORMAL[1]);
                URL css = Navegador.class.getResource(RUTA + "estilos.css");
                if (css != null) escena.getStylesheets().add(css.toExternalForm());
                stage.setScene(escena);
            } else {
                escena.setRoot(raiz);
            }
            double[] t = TAMANOS.getOrDefault(vista, TAM_NORMAL);
            stage.setWidth(t[0]);
            stage.setHeight(t[1]);
            stage.centerOnScreen();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar la vista " + vista, e);
        }
    }
}
