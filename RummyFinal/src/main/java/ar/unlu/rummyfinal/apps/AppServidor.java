package ar.unlu.rummyfinal.apps;

import ar.edu.unlu.rmimvc.RMIMVCException;
import ar.edu.unlu.rmimvc.Util;
import ar.edu.unlu.rmimvc.servidor.Servidor;
import ar.unlu.rummyfinal.modelo.IRummy;
import ar.unlu.rummyfinal.modelo.Rummy;

import javax.swing.JOptionPane;
import java.rmi.RemoteException;
import java.util.ArrayList;

/** Punto de entrada del servidor: pide IP y puerto, y publica el modelo por RMI. */
public class AppServidor {
    public static void main(String[] args) {
        ArrayList<String> ips = Util.getIpDisponibles();
        String ip = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione la IP en la que escuchará peticiones el servidor", "IP del servidor",
                JOptionPane.QUESTION_MESSAGE,
                null,
                ips.toArray(),
                null
        );
        if (ip == null) System.exit(0); // el usuario cerró la ventana

        String puerto = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione el puerto en el que escuchará peticiones el servidor", "Puerto del servidor",
                JOptionPane.QUESTION_MESSAGE,
                null,
                null,
                8888
        );
        if (puerto == null) System.exit(0);

        try {
            IRummy modelo = Rummy.getInstancia();
            new Servidor(ip, Integer.parseInt(puerto.trim())).iniciar(modelo);
        } catch (NumberFormatException e) {
            mostrarErrorYSalir("Puerto inválido. Debe ser un número entero.");
        } catch (RemoteException | RMIMVCException e) {
            mostrarErrorYSalir("No se pudo iniciar el servidor: " + e.getMessage());
        }
    }

    private static void mostrarErrorYSalir(String mensaje) {
        JOptionPane.showMessageDialog(null, mensaje, "Error", JOptionPane.ERROR_MESSAGE);
        System.exit(1);
    }
}
