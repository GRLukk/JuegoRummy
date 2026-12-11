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
    private static String ipCliente;
    private static int    puertoCliente;
    private static String ipServidor;
    private static int    puertoServidor;

    /** Referencia a la ventana del menú, guardada en start() para poder cerrarla luego. */
    private Stage menuStage;

    public static void configurar(String ipCliente, int puertoCliente,
                                  String ipServidor, int puertoServidor) {
        Menu.ipCliente      = ipCliente;
        Menu.puertoCliente  = puertoCliente;
        Menu.ipServidor     = ipServidor;
        Menu.puertoServidor = puertoServidor;
    }

    @Override
    public void start(Stage stage) throws IOException {
        this.menuStage = stage;   // guardar para cerrar después

        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/ar/unlu/rummyfinal/MenuSeleccion.fxml")
        );
        loader.setController(this);

        Scene scene = new Scene(loader.load());
        stage.setTitle("Rummy — Selección de modo");
        stage.setResizable(false);
        stage.setScene(scene);
        stage.show();
    }

    // ---- Handlers de los botones del FXML ----

    /**
     * Vista Consola: abre una ventana JavaFX que emula la terminal.
     */
    @FXML
    private void abrirVistaConsola() {
        try {
            VistaConsola vista = new VistaConsola();
            vista.mostrar();    // abre la ventana (estamos en el hilo FX)

            Controlador controlador = new Controlador(vista);
            vista.setControlador(controlador);
            Cliente cliente = new Cliente(ipCliente, puertoCliente, ipServidor, puertoServidor);
            cliente.iniciar(controlador);

            menuStage.close();

            Thread hiloLobby = new Thread(controlador::iniciarLobby, "rummy-lobby-consola");
            hiloLobby.setDaemon(true);
            hiloLobby.start();
        } catch (IOException e) {
            mostrarError("Error al abrir consola",
                    "No se pudo cargar el FXML.\nDetalle: " + e.getMessage());
        //} catch (RemoteException e) {
        //    mostrarError("Error de conexión",
        //            "No se pudo conectar al servidor RMI.\nDetalle: " + e.getMessage());
        } catch (RMIMVCException e) {
            mostrarError("Error RMI-MVC",
                    "Error al iniciar el cliente.\nDetalle: " + e.getMessage());
        }
    }

    /**
     * Vista Gráfica: abre la ventana JavaFX primero (estamos en el hilo FX)
     * y luego conecta al servidor RMI. Las llamadas de la vista al hilo FX
     * se hacen internamente con Platform.runLater() + CompletableFuture.
     */
    @FXML
    private void abrirVistaGrafica() {
        try {
            VistaGrafica vista = new VistaGrafica();
            vista.mostrar();    // abre la ventana en el hilo FX (estamos en él)

            Controlador controlador = new Controlador(vista);
            vista.setControlador(controlador);
            Cliente cliente = new Cliente(ipCliente, puertoCliente, ipServidor, puertoServidor);
            cliente.iniciar(controlador);

            menuStage.close();

            Thread hiloLobby = new Thread(controlador::iniciarLobby, "rummy-lobby-grafica");
            hiloLobby.setDaemon(true);
            hiloLobby.start();
        } catch (IOException e) {
            mostrarError("Error al abrir la vista gráfica",
                    "No se pudo cargar el FXML.\nDetalle: " + e.getMessage());
        //} catch (RemoteException e) {
        //    mostrarError("Error de conexión",
        //            "No se pudo conectar al servidor RMI.\nDetalle: " + e.getMessage());
        } catch (RMIMVCException e) {
            mostrarError("Error RMI-MVC",
                    "Error al iniciar el cliente.\nDetalle: " + e.getMessage());
        }
    }

    @FXML
    private void salirDelJuego() {
        Platform.exit();
        System.exit(0);
    }

    private void mostrarError(String titulo, String mensaje) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.showAndWait();
    }
}
