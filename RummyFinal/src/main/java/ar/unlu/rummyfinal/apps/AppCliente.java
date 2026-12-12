package ar.unlu.rummyfinal.apps;

import ar.edu.unlu.rmimvc.Util;
import ar.unlu.rummyfinal.vista.VentanaMenu;
import javafx.application.Application;
import javafx.stage.Stage;

import javax.swing.JOptionPane;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Punto de entrada del cliente: pide los datos de conexión y arranca JavaFX
 * con la ventana del menú, donde se elige la vista (consola o gráfica).
 */
public class AppCliente extends Application {
    // Los guarda main() porque JavaFX crea su propia instancia de AppCliente para start()
    private static String ipCliente;
    private static int puertoCliente;
    private static String ipServidor;
    private static int puertoServidor;

    public static void main(String[] args) {

        // ---- 1. IP y puerto propios del cliente ----
        ArrayList<String> ips = Util.getIpDisponibles();

        String ip = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione la IP en la que escuchará peticiones el cliente",
                "IP del cliente",
                JOptionPane.QUESTION_MESSAGE,
                null,
                ips.toArray(),
                null
        );
        if (ip == null) System.exit(0);   // el usuario cerró la ventana

        String portClienteStr = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione el puerto en el que escuchará peticiones el cliente",
                "Puerto del cliente",
                JOptionPane.QUESTION_MESSAGE,
                null,
                null,
                9999
        );
        if (portClienteStr == null) System.exit(0);

        // ---- 2. IP y puerto del servidor ----
        String ipDelServidor = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione la IP en la que corre el servidor",
                "IP del servidor",
                JOptionPane.QUESTION_MESSAGE,
                null,
                null,
                null
        );
        if (ipDelServidor == null) System.exit(0);

        String portServidorStr = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione el puerto en el que corre el servidor",
                "Puerto del servidor",
                JOptionPane.QUESTION_MESSAGE,
                null,
                null,
                8888
        );
        if (portServidorStr == null) System.exit(0);

        // ---- 3. Parsear puertos ----
        try {
            puertoCliente  = Integer.parseInt(portClienteStr.trim());
            puertoServidor = Integer.parseInt(portServidorStr.trim());
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(null,
                    "Puerto inválido. Debe ser un número entero.",
                    "Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
            return;
        }

        ipCliente = ip;
        ipServidor = ipDelServidor;

        // ---- 4. Arrancar JavaFX: llama a start() ----
        launch(args);
    }

    @Override
    public void start(Stage ventana) throws IOException {
        new VentanaMenu(ipCliente, puertoCliente, ipServidor, puertoServidor).mostrar(ventana);
    }
}