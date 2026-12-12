package ar.unlu.rummyfinal.vista;

import ar.edu.unlu.rmimvc.RMIMVCException;
import ar.edu.unlu.rmimvc.cliente.Cliente;
import ar.unlu.rummyfinal.controlador.Controlador;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;
import java.rmi.RemoteException;

/**
 * Ventana inicial del cliente (MenuSeleccion.fxml): el jugador elige con qué
 * interfaz quiere jugar, consola o gráfica, y esa vista se conecta al servidor.
 */
public class VentanaMenu {
    private final String ipCliente;
    private final int puertoCliente;
    private final String ipServidor;
    private final int puertoServidor;

    private Stage ventana;

    public VentanaMenu(String ipCliente, int puertoCliente, String ipServidor, int puertoServidor) {
        this.ipCliente = ipCliente;
        this.puertoCliente = puertoCliente;
        this.ipServidor = ipServidor;
        this.puertoServidor = puertoServidor;
    }

    /** Muestra el menú en la ventana recibida. Debe llamarse desde el hilo de JavaFX. */
    public void mostrar(Stage ventana) throws IOException {
        this.ventana = ventana;
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/ar/unlu/rummyfinal/MenuSeleccion.fxml"));
        loader.setController(this);

        ventana.setTitle("Rummy — Selección de modo");
        ventana.setResizable(false);
        ventana.setScene(new Scene(loader.load()));
        ventana.show();
    }

    //----- BOTONES DEL MENÚ -----
    @FXML
    private void abrirVistaConsola() {
        try {
            VistaConsola vista = new VistaConsola();
            vista.mostrar();
            jugarCon(vista);
        } catch (IOException e) {
            mostrarError("No se pudo abrir la consola", e.getMessage());
        }
    }

    @FXML
    private void abrirVistaGrafica() {
        try {
            VistaGrafica vista = new VistaGrafica();
            vista.mostrar();
            jugarCon(vista);
        } catch (IOException e) {
            mostrarError("No se pudo abrir la vista gráfica", e.getMessage());
        }
    }

    @FXML
    private void salirDelJuego() {
        Platform.exit();
        System.exit(0);
    }

    /** Crea el controlador de la vista elegida, lo conecta al servidor y entra a la sala. */
    private void jugarCon(IVista vista) {
        Controlador controlador = new Controlador(vista);
        vista.setControlador(controlador);
        try {
            new Cliente(ipCliente, puertoCliente, ipServidor, puertoServidor).iniciar(controlador);
        } catch (RMIMVCException | RemoteException e) {
            mostrarError("No se pudo conectar con el servidor", e.getMessage());
            return;
        }
        ventana.close();

        // La sala de espera bloquea mientras espera al usuario: va en su propio hilo
        Thread hiloLobby = new Thread(controlador::iniciarLobby, "rummy-lobby");
        hiloLobby.setDaemon(true);
        hiloLobby.start();
    }

    private void mostrarError(String titulo, String detalle) {
        Alert alerta = new Alert(Alert.AlertType.ERROR);
        alerta.setTitle(titulo);
        alerta.setHeaderText(null);
        alerta.setContentText(detalle);
        alerta.showAndWait();
    }
}
