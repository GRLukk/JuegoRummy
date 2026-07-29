package ar.unlu.rummyfinal;

import ar.unlu.rummyfinal.controller.Controlador;
import ar.unlu.rummyfinal.model.*;
import ar.unlu.rummyfinal.view.*;
import javafx.application.Application;
import javafx.stage.Stage;

import javax.swing.*;
import java.util.ArrayList;
import java.util.List;

public class App extends Application {
    public static void main(String[] args) {
        String[] opciones = {"Consola", "Ventana Gráfica"};
        IVista vista = null;

        int visualizacion = JOptionPane.showOptionDialog(
                null,
                "¿Cómo desea visualizar el juego Rummy?",
                "Selección de Vista",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                opciones,                                 // Pasamos el arreglo
                opciones[0]                               // Opción por defecto
        );
        if (visualizacion == 0){
            vista = new VistaConsola();
        } else{
            vista = new VistaGrafica();
        }
        //VistaConsola vista = new VistaConsola();
        List<Jugador> nombres = vista.pedirDatosJugadores();
        Rummy juego = new Rummy(nombres);
        Controlador controlador = new Controlador(vista);
        controlador.iniciarPartida();
    }

    @Override
    public void start(Stage stage) throws Exception {

    }
}
