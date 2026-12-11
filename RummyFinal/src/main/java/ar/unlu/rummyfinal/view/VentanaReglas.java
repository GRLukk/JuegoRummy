package ar.unlu.rummyfinal.view;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

/**
 * Cartel con las reglas del juego, en 4 diapositivas.
 * Se navega con las flechas de la ventana o con las del teclado.
 */
public class VentanaReglas {

    private record Diapositiva(String titulo, String texto, Supplier<Node> ilustracion) {
    }

    private Stage ventana;

    @FXML private Label lblTitulo;
    @FXML private Label lblContador;
    @FXML private Label lblTexto;
    @FXML private VBox panelIlustracion;
    @FXML private Button btnAnterior;
    @FXML private Button btnSiguiente;

    private final List<Diapositiva> diapositivas = List.of(
            new Diapositiva("REGLAS",
                    "El Rummy es un juego de cartas donde el objetivo es quedarte sin cartas, "
                            + "combinándolas en jugadas sobre la mesa antes que tus oponentes.\n"
                            + "Al comenzar, cada jugador recibe 7 cartas (10 si son 2 jugadores).",
                    this::ilustracionMano),
            new Diapositiva("MAZO Y POZO",
                    "Repartidas las cartas, las que sobran se dejan boca abajo formando el mazo "
                            + "y se da vuelta la primera en el pozo de descarte.\n"
                            + "En cada turno primero robás una carta, del mazo o del pozo. "
                            + "Para terminar tu turno descartás una carta en el pozo.",
                    this::ilustracionMazoYPozo),
            new Diapositiva("JUGADAS",
                    "Después de robar podés bajar jugadas a la mesa o enganchar cartas en las que ya están. "
                            + "La pierna son 3 o 4 cartas del mismo número y de palos distintos. "
                            + "La escalera son 3 o más cartas seguidas del mismo palo (el As puede ser el 1 "
                            + "o ir después de la K). El comodín reemplaza a cualquier carta.",
                    this::ilustracionJugadas),
            new Diapositiva("PUNTAJE",
                    "Gana la ronda quien se queda sin cartas. Los demás suman las cartas que les quedan: "
                            + "J, Q y K valen 10, el As 15, el comodín 25 y el resto su número.\n"
                            + "Si bajás todas tus cartas en un solo turno hacés RUMMY y los puntos se duplican.\n"
                            + "En el modo Puntos se juega hasta que alguien llega al límite, "
                            + "y gana quien tiene menos puntos.",
                    this::ilustracionPuntaje));

    private int actual = 0;

    /**
     * Muestra el cartel encima de la ventana "dueno" y espera a que el jugador lo cierre.
     * Se llama desde el hilo del controlador, nunca desde el de JavaFX.
     */
    public static void mostrarYEsperar(Window dueno) throws IOException {
        CompletableFuture<Void> cerrado = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                VentanaReglas reglas = new VentanaReglas();
                reglas.abrir(dueno);
                reglas.ventana.setOnHidden(evento -> cerrado.complete(null));
            } catch (IOException e) {
                cerrado.completeExceptionally(e);
            }
        });
        try {
            cerrado.join();
        } catch (CompletionException e) {
            throw (IOException) e.getCause();
        }
    }

    private void abrir(Window dueno) throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/ar/unlu/rummyfinal/Reglas.fxml"));
        loader.setController(this);
        Parent raiz = loader.load();

        Scene escena = new Scene(raiz);
        escena.setOnKeyPressed(evento -> {
            if (evento.getCode() == KeyCode.LEFT) onAnterior();
            if (evento.getCode() == KeyCode.RIGHT) onSiguiente();
            if (evento.getCode() == KeyCode.ESCAPE) onCerrar();
        });

        ventana = new Stage();
        ventana.initOwner(dueno);
        ventana.initModality(Modality.WINDOW_MODAL); // la mesa no responde hasta cerrarlo
        ventana.setTitle("Rummy — Reglas del juego");
        ventana.setResizable(false);
        ventana.setScene(escena);
        mostrarDiapositiva();
        ventana.show();
    }

    //----- NAVEGACIÓN -----
    @FXML
    private void onAnterior() {
        if (actual > 0) {
            actual--;
            mostrarDiapositiva();
        }
    }

    @FXML
    private void onSiguiente() {
        if (actual < diapositivas.size() - 1) {
            actual++;
            mostrarDiapositiva();
        }
    }

    @FXML
    private void onCerrar() {
        ventana.close();
    }

    private void mostrarDiapositiva() {
        Diapositiva diapositiva = diapositivas.get(actual);
        lblTitulo.setText(diapositiva.titulo());
        lblContador.setText((actual + 1) + "/" + diapositivas.size());
        lblTexto.setText(diapositiva.texto());
        panelIlustracion.getChildren().setAll(diapositiva.ilustracion().get());
        btnAnterior.setDisable(actual == 0);
        btnSiguiente.setDisable(actual == diapositivas.size() - 1);
    }

    //----- ILUSTRACIONES -----
    private Node ilustracionMano() {
        return abanico(carta("J", "♠"), carta("6", "♥"), carta("7", "♦"), carta("9", "♠"),
                carta("2", "♠"), carta("4", "♣"), carta("Q", "♥"));
    }

    private Node ilustracionMazoYPozo() {
        VBox mazo = conTitulo(dorso(), "MAZO");
        VBox pozo = conTitulo(carta("6", "♦"), "POZO");
        HBox fila = new HBox(30, mazo, pozo);
        fila.setAlignment(Pos.CENTER);
        return fila;
    }

    private Node ilustracionJugadas() {
        HBox fila = new HBox(34,
                conTitulo(abanico(carta("K", "♠"), carta("K", "♥"), carta("K", "♦")), "PIERNA"),
                conTitulo(abanico(carta("J", "♠"), carta("Q", "♠"), carta("K", "♠")), "ESCALERA"),
                conTitulo(abanico(carta("7", "♥"), comodin(), carta("9", "♥")), "CON COMODÍN"));
        fila.setAlignment(Pos.CENTER);
        return fila;
    }

    private Node ilustracionPuntaje() {
        Label suma = new Label("10 + 6 + 3 + 7 + 9  =  35 puntos");
        suma.setStyle("-fx-text-fill: #d9ae4f; -fx-font-size: 15; -fx-font-weight: bold;");
        VBox caja = new VBox(10,
                abanico(carta("J", "♠"), carta("6", "♥"), carta("3", "♣"), carta("7", "♦"), carta("9", "♠")),
                suma);
        caja.setAlignment(Pos.CENTER);
        return caja;
    }

    private VBox conTitulo(Node contenido, String titulo) {
        Label etiqueta = new Label(titulo);
        etiqueta.setStyle("-fx-text-fill: white; -fx-font-size: 12; -fx-font-weight: bold;");
        VBox caja = new VBox(8, contenido, etiqueta);
        caja.setAlignment(Pos.CENTER);
        return caja;
    }

    /** Cartas superpuestas, como en la mano de un jugador. */
    private HBox abanico(Node... cartas) {
        HBox abanico = new HBox(-28, cartas);
        abanico.setAlignment(Pos.CENTER);
        return abanico;
    }

    private StackPane carta(String valor, String palo) {
        boolean roja = palo.equals("♥") || palo.equals("♦");
        String color = roja ? "#c62828" : "#111111";

        Label esquina = new Label(valor + "\n" + palo);
        esquina.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 14; -fx-font-weight: bold; -fx-text-alignment: center;");
        Label centro = new Label(palo);
        centro.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 30;");

        StackPane carta = baseCarta("white");
        StackPane.setAlignment(esquina, Pos.TOP_LEFT);
        carta.getChildren().addAll(centro, esquina);
        return carta;
    }

    private StackPane comodin() {
        Label estrella = new Label("★");
        estrella.setStyle("-fx-text-fill: #7b1fa2; -fx-font-size: 34;");
        Label texto = new Label("COMODÍN");
        texto.setStyle("-fx-text-fill: #7b1fa2; -fx-font-size: 7; -fx-font-weight: bold;");
        StackPane.setAlignment(texto, Pos.TOP_CENTER);

        StackPane carta = baseCarta("white");
        carta.getChildren().addAll(estrella, texto);
        return carta;
    }

    private StackPane dorso() {
        Label adorno = new Label("✦");
        adorno.setStyle("-fx-text-fill: white; -fx-font-size: 30;");
        StackPane carta = baseCarta("#b71c1c");
        carta.setStyle(carta.getStyle() + "-fx-border-color: white; -fx-border-width: 4;");
        carta.getChildren().add(adorno);
        return carta;
    }

    private StackPane baseCarta(String fondo) {
        StackPane carta = new StackPane();
        carta.setPrefSize(58, 82);
        carta.setMinSize(58, 82);
        carta.setMaxSize(58, 82);
        carta.setStyle("-fx-background-color: " + fondo + "; -fx-background-radius: 6; -fx-border-radius: 6;"
                + "-fx-border-color: #9e9e9e; -fx-padding: 4;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.6), 6, 0.3, 1, 1);");
        return carta;
    }
}
