package ar.unlu.rummyfinal.apps;

import java.rmi.RemoteException;
import java.util.ArrayList;

import javax.sound.sampled.Control;
import javax.swing.JOptionPane;

import ar.unlu.rummyfinal.controller.Controlador;
import ar.unlu.rummyfinal.view.IVista;
import ar.unlu.rummyfinal.view.VistaConsola;
import ar.unlu.rummyfinal.view.VistaGrafica;
import ar.edu.unlu.rmimvc.RMIMVCException;
import ar.edu.unlu.rmimvc.Util;
import ar.edu.unlu.rmimvc.cliente.Cliente;

public class AppCliente {

    public static void main(String[] args) {
        ArrayList<String> ips = Util.getIpDisponibles();
        String ip = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione la IP en la que escuchará peticiones el cliente", "IP del cliente",
                JOptionPane.QUESTION_MESSAGE,
                null,
                ips.toArray(),
                null
        );
        String port = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione el puerto en el que escuchará peticiones el cliente", "Puerto del cliente",
                JOptionPane.QUESTION_MESSAGE,
                null,
                null,
                9999
        );
        String ipServidor = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione la IP en la corre el servidor", "IP del servidor",
                JOptionPane.QUESTION_MESSAGE,
                null,
                null,
                null
        );
        String portServidor = (String) JOptionPane.showInputDialog(
                null,
                "Seleccione el puerto en el que corre el servidor", "Puerto del servidor",
                JOptionPane.QUESTION_MESSAGE,
                null,
                null,
                8888
        );
        Object[] opciones = {"Consola", "Ventana Gráfica"};
        int eleccion = JOptionPane.showOptionDialog(
                null,
                "Seleccione el modo de vista para jugar al Rummy:",
                "Modo de Visualización",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                opciones,
                opciones[0]
        );
        try {
            IVista vista = null;
            if (eleccion == 0) {
                System.out.println("Iniciando el juego en modo Consola...");
                vista = new VistaConsola();
            } else if (eleccion == 1) {
                System.out.println("Iniciando el juego en modo Ventana Gráfica...");
                vista = new VistaGrafica();
            } else {
                System.out.println("No se seleccionó ninguna vista. Saliendo del juego...");
                System.exit(0);
            }
            Controlador controlador = new Controlador(vista);
            vista.setControlador(controlador);
            Cliente c = new Cliente(ip, Integer.parseInt(port), ipServidor, Integer.parseInt(portServidor));
            c.iniciar(controlador);
            if (controlador.getJuegoFinalizado()) {
                if (controlador.getJuegoFinalizado() && controlador.getCantidadJugadores() < 4) {
                    /*if (controlador.primerJugador()){
                        controlador.setAnfitrion(true);
                        vista.pantallaEspera();
                    }else {
                        controlador.setAnfitrion(false);
                        vista.pantallaEspera();
                    }*/
                    //vista.pantallaEspera();

                    //COSAS QUE ME QUEDARON EN LA CLASE APP y ni idea
                    /*
                    List<Jugador> nombres = vista.pedirDatosJugadores();
                    Rummy juego = new Rummy();
                    Controlador controlador = new Controlador(vista);
                    controlador.iniciarPartida();
                     */

                } else if (controlador.getCantidadJugadores() == -1) {
                    System.out.println(">>> ERROR: Conexión invalida (RemoteException)");
                    System.exit(0);
                } else {
                    System.out.println(">>> ERROR: Máximo de jugadores alcanzado");
                    System.exit(0);
                }
            //} else if (controlador.publicoPermitido()) {
                //vista.activarSoloChat();
            } else {
                System.out.println("ERROR: El juego ya fue iniciado");
                System.exit(0);
            }
        } catch (RemoteException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        } catch (RMIMVCException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
    }
}