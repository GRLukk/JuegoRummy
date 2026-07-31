package ar.unlu.rummyfinal.apps;

import ar.edu.unlu.rmimvc.Util;
import ar.unlu.rummyfinal.view.Menu;

import javax.swing.JOptionPane;
import java.util.ArrayList;

/**
 * Punto de entrada del cliente.
 * Responsabilidad única: recoger los parámetros de conexión RMI mediante
 * diálogos JOptionPane y luego lanzar la aplicación JavaFX (Menu).
 *
 * Toda la lógica de selección de vista y de conexión vive en Menu.java.
 */
public class AppCliente {

    public static void main(String[] args) {

        // ---- 1. IP y puerto propios del cliente ----
        ArrayList<String> ips = Util.getIpDisponibles();

        String ipCliente = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione la IP en la que escuchará peticiones el cliente",
                "IP del cliente",
                JOptionPane.QUESTION_MESSAGE,
                null,
                ips.toArray(),
                null
        );
        if (ipCliente == null) System.exit(0);   // el usuario cerró la ventana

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
        String ipServidor = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione la IP en la que corre el servidor",
                "IP del servidor",
                JOptionPane.QUESTION_MESSAGE,
                null,
                null,
                null
        );
        if (ipServidor == null) System.exit(0);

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
        int puertoCliente;
        int puertoServidor;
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

        // ---- 4. Inyectar parámetros en Menu y lanzar JavaFX ----
        Menu.configurar(ipCliente, puertoCliente, ipServidor, puertoServidor);
        javafx.application.Application.launch(Menu.class, args);
    }
}