package pe.uni.fiee.urna;

import javafx.application.Application;
import javafx.stage.Stage;
import pe.uni.fiee.urna.util.Navegador;

public class App extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("Urna Electrónica Verificable — UNI");
        stage.setMinWidth(520);
        stage.setMinHeight(460);
        Navegador.iniciar(stage);
        Navegador.ir(Navegador.LOGIN);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
