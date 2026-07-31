package ar.unlu.rummyfinal.view;

import ar.edu.unlu.rmimvc.RMIMVCException;
import ar.edu.unlu.rmimvc.cliente.Cliente;
import ar.unlu.rummyfinal.controller.Controlador;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.stage.Stage;

import java.io.IOException;
import java.rmi.RemoteException;

/**
 * Menu es a la vez:
 *  - La aplicación JavaFX (extiende Application) que se lanza desde AppCliente.
 *  - El controller del FXML MenuSeleccion.fxml.
 *
 * AppCliente le pasa los datos de conexión mediante parámetros estáticos
 * antes de llamar a Application.launch().
 */
public class Menu extends Application {

    // ---- Parámetros de conexión inyectados por AppCliente ----
    private static String ipCliente;
    private static int    puertoCliente;
    private static String ipServidor;
    private static int    puertoServidor;

    /**
     * Llamado por AppCliente antes de Application.launch() para
     * inyectar los datos de conexión RMI.
     */
    public static void configurar(String ipCliente, int puertoCliente,
                                  String ipServidor, int puertoServidor) {
        Menu.ipCliente      = ipCliente;
        Menu.puertoCliente  = puertoCliente;
        Menu.ipServidor     = ipServidor;
        Menu.puertoServidor = puertoServidor;
    }

    // ---- Ciclo de vida JavaFX ----

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/ar/unlu/rummyfinal/MenuSeleccion.fxml")
        );
        // El FXMLLoader instancia esta misma clase como controller gracias
        // al atributo fx:controller del FXML. Como ya está instanciada por
        // JavaFX, le pasamos la instancia actual para que use los métodos
        // de acción correctos.
        loader.setController(this);

        Scene scene = new Scene(loader.load());
        stage.setTitle("Rummy — Selección de modo");
        stage.setResizable(false);
        stage.setScene(scene);
        stage.show();
    }

    // ---- Handlers de los botones del FXML ----

    @FXML
    private void abrirVistaConsola() {
        IVista vista = new VistaConsola();
        conectarYJugar(vista);
    }

    @FXML
    private void abrirVistaGrafica() {
        IVista vista = new VistaGrafica();
        conectarYJugar(vista);
    }

    @FXML
    private void salirDelJuego() {
        Platform.exit();
        System.exit(0);
    }

    // ---- Lógica de conexión RMI ----

    /**
     * Crea el Controlador con la vista elegida, conecta al servidor RMI
     * y cierra la ventana de menú. Si la conexión falla muestra un alert.
     *
     * @param vista la implementación de IVista que el usuario eligió.
     */
    private void conectarYJugar(IVista vista) {
        try {
            Controlador controlador = new Controlador(vista);
            vista.setControlador(controlador);

            Cliente cliente = new Cliente(
                    ipCliente, puertoCliente,
                    ipServidor, puertoServidor
            );
            cliente.iniciar(controlador);

            // Conexión exitosa: cerramos el menú (la vista ya se hace cargo)
            Stage menuStage = (Stage) Stage.getWindows()
                    .stream()
                    .filter(javafx.stage.Window::isShowing)
                    .findFirst()
                    .orElse(null);
            if (menuStage != null) {
                menuStage.close();
            }

        } catch (RemoteException e) {
            mostrarError("Error de conexión",
                    "No se pudo conectar al servidor RMI.\nDetalle: " + e.getMessage());
        } catch (RMIMVCException e) {
            mostrarError("Error RMI-MVC",
                    "Error al iniciar el cliente RMI-MVC.\nDetalle: " + e.getMessage());
        }
    }

    private void mostrarError(String titulo, String mensaje) {
        Alert alert = new Alert(AlertType.ERROR);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}
