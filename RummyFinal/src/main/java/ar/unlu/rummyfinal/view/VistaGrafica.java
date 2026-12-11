package ar.unlu.rummyfinal.view;

import ar.unlu.rummyfinal.controller.Controlador;
import ar.unlu.rummyfinal.model.Carta;
import ar.unlu.rummyfinal.model.Evento;
import ar.unlu.rummyfinal.model.Jugada;
import ar.unlu.rummyfinal.model.Jugador;
import ar.unlu.rummyfinal.model.Modalidad;
import ar.unlu.rummyfinal.model.PuntajeRanking;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputDialog;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

/**
 * Vista gráfica: el tablero sobre el tapete, con las cartas dibujadas.
 *
 *  - Los métodos mostrar* redibujan con Platform.runLater() y vuelven enseguida.
 *  - Los métodos pedir* dejan tocar solo lo que corresponde (botones, cartas, mazo...)
 *    y esperan, en el hilo del controlador, a que el usuario elija.
 *
 * Todos los campos que no son @FXML se usan únicamente desde el hilo de JavaFX.
 * El FXML no tiene fx:controller: se asigna con loader.setController(this) en mostrar().
 */
public class VistaGrafica implements IVista {

    // Ancho en pantalla de cada tipo de carta
    private static final double ANCHO_MI_MANO = 86;
    private static final double ANCHO_PILA = 70;
    private static final double ANCHO_MESA = 54;
    private static final double ANCHO_RIVAL = 46;
    /** Cuánto sube una carta de la mano al pasar el mouse y al elegirla. */
    private static final double SUBIDA_AL_APUNTAR = -12;
    private static final double SUBIDA_ELEGIDA = -26;
    private static final String ELEGIDA = "elegida";

    /** Qué se le está pidiendo al usuario que toque. */
    private enum Seleccion { NINGUNA, MAZO_O_POZO, UNA_CARTA, VARIAS_CARTAS, JUGADA }

    // ===== Controles inyectados por FXMLLoader =====
    @FXML private StackPane raiz;
    @FXML private VBox zonaArriba;
    @FXML private VBox zonaIzquierda;
    @FXML private VBox zonaDerecha;
    @FXML private HBox filaPilas;
    @FXML private StackPane mazo;
    @FXML private ImageView imgMazo;
    @FXML private Label lblMazo;
    @FXML private Label lblRotuloMazo;
    @FXML private Label lblRotuloPozo;
    @FXML private StackPane pozo;
    @FXML private Label lblEstado;
    @FXML private ScrollPane scrollMesa;
    @FXML private FlowPane mesa;
    @FXML private HBox miMano;
    @FXML private Label lblMiJugador;
    @FXML private Button btnRobarMazo;
    @FXML private Button btnRobarPozo;
    @FXML private Button btnBajar;
    @FXML private Button btnEnganchar;
    @FXML private Button btnDescartar;
    @FXML private Button btnConfirmar;
    @FXML private Button btnCancelar;
    @FXML private ScrollPane scrollLog;
    @FXML private Label lblLog;
    @FXML private Label lblAviso;
    @FXML private VBox panelCentral;
    @FXML private Label lblPanelTitulo;
    @FXML private Label lblPanelTexto;
    @FXML private Button btnPanel;

    // ===== Estado interno =====
    private Controlador controlador;
    private Stage stage;

    private Seleccion seleccion = Seleccion.NINGUNA;
    /** Respuesta que espera el pedido en curso; null si no hay ninguno. */
    private CompletableFuture<Integer> respuesta;
    private final List<Integer> cartasElegidas = new ArrayList<>();
    private volatile List<Integer> cartasConfirmadas = new ArrayList<>();
    /** true mientras el panel central espera que se toque su botón. */
    private boolean panelEsperando = false;
    /** true cuando la próxima mano que se dibuje es una mano recién repartida. */
    private boolean repartir = true;
    private SequentialTransition animacionAviso;
    /** Mi posición en la lista de jugadores, según el último tablero dibujado. */
    private int miIndice = 0;

    // =========================================================
    // Inicialización
    // =========================================================

    /**
     * Carga el FXML y muestra la ventana de juego.
     * DEBE llamarse desde el hilo FX (p.ej. desde un botón de VentanaMenu).
     */
    public void mostrar() throws IOException {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/ar/unlu/rummyfinal/VistaGrafica.fxml"));
        loader.setController(this);   // ← asignar ANTES de load()
        Parent root = loader.load();  // ← inyecta los @FXML y llama a initialize()

        stage = new Stage();
        stage.setTitle("Rummy — Vista Gráfica");
        stage.setMinWidth(1000);
        stage.setMinHeight(680);
        stage.setScene(new Scene(root));
        stage.show();
    }

    /** Lo llama FXMLLoader cuando ya están inyectados los controles. */
    @FXML
    private void initialize() {
        imgMazo.setImage(ImagenesCartas.dorso(ANCHO_PILA).getImage());
        darEstilos();
        // Un botón oculto no ocupa lugar en la barra
        for (Button boton : botonesDeAccion()) {
            boton.managedProperty().bind(boton.visibleProperty());
        }
        btnPanel.managedProperty().bind(btnPanel.visibleProperty());
        habilitarSolo();
    }

    /** Aplica el aspecto de cada parte fija del tablero. */
    private void darEstilos() {
        EstilosTablero.ponerTapete(raiz);
        raiz.setStyle(EstilosTablero.FUENTE);
        lblMazo.setStyle(EstilosTablero.CONTADOR);
        lblRotuloMazo.setStyle(EstilosTablero.ROTULO);
        lblRotuloPozo.setStyle(EstilosTablero.ROTULO);
        lblEstado.setStyle(EstilosTablero.ESTADO);
        lblMiJugador.setStyle(EstilosTablero.ETIQUETA_JUGADOR);
        scrollMesa.setStyle(EstilosTablero.MESA);
        scrollLog.setStyle(EstilosTablero.LOG);
        lblLog.setStyle(EstilosTablero.TEXTO_LOG);
        lblAviso.setStyle(EstilosTablero.AVISO);
        panelCentral.setStyle(EstilosTablero.PANEL);
        lblPanelTitulo.setStyle(EstilosTablero.PANEL_TITULO);
        lblPanelTexto.setStyle(EstilosTablero.PANEL_TEXTO);
        imgMazo.setEffect(EstilosTablero.sombraCarta());
        for (Button boton : botonesDeAccion()) {
            EstilosTablero.darEstiloBoton(boton, boton == btnCancelar);
        }
        EstilosTablero.darEstiloBoton(btnPanel, false);
    }

    // =========================================================
    // IVista — pantallas (no bloqueantes)
    // =========================================================

    @Override
    public void mostrarMiTurno(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores, int miIndice) {
        dibujarTablero("Tu turno", topePozo, cartasEnMazo, jugadores, miIndice, miIndice);
    }

    @Override
    public void mostrarEsperandoTurno(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores,
                                      int miIndice, int indiceJugadorActual) {
        String estado = "Turno de " + jugadores.get(indiceJugadorActual).getNombre() + "...";
        dibujarTablero(estado, topePozo, cartasEnMazo, jugadores, miIndice, indiceJugadorActual);
    }

    @Override
    public void mostrarLobby(List<Jugador> jugadores, int miIndice, List<String> nombresEsperados,
                             List<PuntajeRanking> ranking) {
        String texto = FormatoVista.lobby(jugadores, miIndice, nombresEsperados, ranking);
        Platform.runLater(() -> mostrarPanel("Sala de espera", texto));
    }

    @Override
    public void mostrarPuntajesParciales(List<Jugador> jugadores) {
        String tabla = FormatoVista.puntajes(jugadores);
        Platform.runLater(() -> {
            // La mesa queda como terminó la ronda (con la última jugada del que cortó)
            habilitarSolo();
            lblEstado.setText("Fin de la ronda");
            dibujarRivales(jugadores, miIndice, -1);
            dibujarMesa(jugadores);
            dibujarMiMano(jugadores.get(miIndice), false);
            mostrarPanel("Fin de la ronda", tabla);
        });
        esperarBotonDelPanel("Continuar");
        Platform.runLater(() -> repartir = true); // si hay otra ronda, se reparte de nuevo
    }

    @Override
    public void mostrarGanador(String nombre, List<PuntajeRanking> ranking) {
        String tabla = FormatoVista.ranking(ranking);
        Platform.runLater(() -> {
            habilitarSolo();
            lblEstado.setText("¡El juego terminó!");
            mostrarPanel("¡Ganó " + nombre + "!", tabla + "\n¡Gracias por jugar!");
        });
        registrar("¡El juego terminó! El ganador es: " + nombre + ".");
    }

    // =========================================================
    // Dibujo del tablero (siempre en el hilo FX)
    // =========================================================

    private void dibujarTablero(String estado, Carta topePozo, int cartasEnMazo,
                                List<Jugador> jugadores, int miIndice, int indiceActual) {
        Platform.runLater(() -> {
            this.miIndice = miIndice;
            if (!panelEsperando) {
                panelCentral.setVisible(false);
            }
            if (indiceActual != miIndice) {
                habilitarSolo();
            }
            filaPilas.setVisible(true);
            lblEstado.setText(estado);
            lblMazo.setText(String.valueOf(cartasEnMazo));
            imgMazo.setVisible(cartasEnMazo > 0);
            dibujarPozo(topePozo);
            dibujarRivales(jugadores, miIndice, indiceActual);
            dibujarMesa(jugadores);
            dibujarMiMano(jugadores.get(miIndice), miIndice == indiceActual);
            marcarSeleccionables();
        });
    }

    private void dibujarPozo(Carta tope) {
        if (tope != null) {
            pozo.getChildren().setAll(ImagenesCartas.frente(tope, ANCHO_PILA));
        } else {
            pozo.getChildren().setAll(EstilosTablero.pozoVacio(ANCHO_PILA, ANCHO_PILA * ImagenesCartas.PROPORCION));
        }
    }

    /** Los rivales se sientan en orden de turno: el siguiente a mí queda a mi izquierda. */
    private void dibujarRivales(List<Jugador> jugadores, int miIndice, int indiceActual) {
        zonaArriba.getChildren().clear();
        zonaIzquierda.getChildren().clear();
        zonaDerecha.getChildren().clear();

        VBox[] asientos = switch (jugadores.size()) {
            case 2 -> new VBox[]{zonaArriba};
            case 3 -> new VBox[]{zonaIzquierda, zonaDerecha};
            default -> new VBox[]{zonaIzquierda, zonaArriba, zonaDerecha};
        };
        for (int k = 1; k < jugadores.size(); k++) {
            int indice = (miIndice + k) % jugadores.size();
            Jugador rival = jugadores.get(indice);
            VBox asiento = asientos[k - 1];
            boolean deCostado = asiento != zonaArriba;

            // De costado las cartas van giradas y apiladas hacia abajo
            Pane cartas = deCostado ? new VBox(-ANCHO_RIVAL * 0.72) : new HBox(-ANCHO_RIVAL * 0.62);
            for (int c = 0; c < rival.getCantidadCartas(); c++) {
                ImageView dorso = ImagenesCartas.dorso(ANCHO_RIVAL);
                if (deCostado) {
                    dorso.setRotate(90);
                    cartas.getChildren().add(new Group(dorso)); // el Group ocupa el lugar ya girado
                } else {
                    cartas.getChildren().add(dorso);
                }
            }
            if (cartas instanceof HBox fila) fila.setAlignment(Pos.CENTER);
            if (cartas instanceof VBox columna) columna.setAlignment(Pos.CENTER);

            asiento.getChildren().addAll(etiquetaJugador(rival, indice == indiceActual), cartas);
        }
    }

    private Label etiquetaJugador(Jugador jugador, boolean enTurno) {
        Label etiqueta = new Label(jugador.getNombre() + "  ·  " + jugador.getPuntajeAcumulado() + " pts");
        etiqueta.setStyle(enTurno ? EstilosTablero.ETIQUETA_EN_TURNO : EstilosTablero.ETIQUETA_JUGADOR);
        return etiqueta;
    }

    /**
     * Las jugadas se dibujan jugador por jugador, en el mismo orden que
     * IRummy.getAllJugadasEnMesa(): así la posición de cada una es la que espera el modelo.
     */
    private void dibujarMesa(List<Jugador> jugadores) {
        mesa.getChildren().clear();
        int posicion = 0;
        for (Jugador jugador : jugadores) {
            for (Jugada jugada : jugador.getJugadasBajadas()) {
                HBox cartas = new HBox(-ANCHO_MESA * 0.6);
                for (Carta carta : jugada.getCartas()) {
                    cartas.getChildren().add(ImagenesCartas.frente(carta, ANCHO_MESA));
                }
                Label duenio = new Label(jugador.getNombre());
                duenio.setStyle(EstilosTablero.DUENIO_JUGADA);

                VBox grupo = new VBox(3, cartas, duenio);
                grupo.setStyle(EstilosTablero.JUGADA);
                int destino = posicion++;
                grupo.setOnMouseClicked(evento -> {
                    if (seleccion == Seleccion.JUGADA) responder(destino);
                });
                grupo.setOnMouseEntered(evento -> {
                    if (seleccion == Seleccion.JUGADA) grupo.setStyle(EstilosTablero.JUGADA_ELEGIBLE_RESALTADA);
                });
                grupo.setOnMouseExited(evento -> {
                    if (seleccion == Seleccion.JUGADA) grupo.setStyle(EstilosTablero.JUGADA_ELEGIBLE);
                });
                mesa.getChildren().add(grupo);
            }
        }
    }

    private void dibujarMiMano(Jugador yo, boolean esMiTurno) {
        List<Carta> mano = yo.getMano();
        miMano.getChildren().clear();
        // Con muchas cartas se superponen más para que entren
        miMano.setSpacing(mano.size() > 9 ? -ANCHO_MI_MANO * 0.45 : -ANCHO_MI_MANO * 0.25);
        for (int i = 0; i < mano.size(); i++) {
            ImageView carta = ImagenesCartas.frente(mano.get(i), ANCHO_MI_MANO);
            int posicion = i;
            carta.setOnMouseClicked(evento -> elegirCarta(posicion, carta));
            // Al apuntarla se levanta un poco, si se está eligiendo una carta
            carta.setOnMouseEntered(evento -> {
                if (eligiendoCartas() && !estaElegida(carta)) carta.setTranslateY(SUBIDA_AL_APUNTAR);
            });
            carta.setOnMouseExited(evento -> {
                if (!estaElegida(carta)) carta.setTranslateY(0);
            });
            miMano.getChildren().add(carta);
        }
        if (repartir && !mano.isEmpty()) {
            repartir = false;
            animarReparto();
        }

        String apertura = yo.haBajadoEnTurnosAnteriores() ? "ya abrió" : "busca RUMMY";
        lblMiJugador.setText(yo.getNombre() + "  ·  " + yo.getPuntajeAcumulado() + " pts  ·  " + apertura);
        lblMiJugador.setStyle(esMiTurno ? EstilosTablero.ETIQUETA_EN_TURNO : EstilosTablero.ETIQUETA_JUGADOR);
    }

    /** Las cartas de la mano llegan una por una desde arriba. */
    private void animarReparto() {
        List<Node> cartas = miMano.getChildren();
        for (int i = 0; i < cartas.size(); i++) {
            Node carta = cartas.get(i);
            carta.setOpacity(0);

            TranslateTransition llega = new TranslateTransition(Duration.millis(280), carta);
            llega.setFromY(-180);
            llega.setToY(0);
            FadeTransition aparece = new FadeTransition(Duration.millis(280), carta);
            aparece.setFromValue(0);
            aparece.setToValue(1);

            ParallelTransition reparto = new ParallelTransition(llega, aparece);
            reparto.setDelay(Duration.millis(90 * i));
            reparto.play();
        }
    }

    // =========================================================
    // Panel central y mensajes
    // =========================================================

    private void mostrarPanel(String titulo, String texto) {
        lblPanelTitulo.setText(titulo);
        lblPanelTexto.setText(texto);
        panelCentral.setVisible(true);
    }

    /** Muestra un botón en el panel central y espera a que el usuario lo toque. */
    private void esperarBotonDelPanel(String textoBoton) {
        CompletableFuture<Void> tocado = new CompletableFuture<>();
        Platform.runLater(() -> {
            panelEsperando = true;
            btnPanel.setText(textoBoton);
            btnPanel.setVisible(true);
            btnPanel.setOnAction(evento -> {
                btnPanel.setVisible(false);
                panelEsperando = false;
                tocado.complete(null);
            });
        });
        tocado.join();
    }

    private void registrar(String mensaje) {
        Platform.runLater(() -> {
            lblLog.setText(lblLog.getText().isEmpty() ? mensaje : lblLog.getText() + "\n" + mensaje);
            scrollLog.layout();
            scrollLog.setVvalue(1.0); // baja hasta el último mensaje
        });
    }

    /** Mensaje importante: va al registro y además aparece unos segundos sobre la mesa. */
    private void avisar(String mensaje) {
        registrar(mensaje);
        Platform.runLater(() -> {
            if (animacionAviso != null) {
                animacionAviso.stop();
            }
            lblAviso.setText(mensaje);
            lblAviso.setOpacity(1);
            lblAviso.setVisible(true);
            FadeTransition desaparece = new FadeTransition(Duration.millis(600), lblAviso);
            desaparece.setToValue(0);
            animacionAviso = new SequentialTransition(new PauseTransition(Duration.seconds(2.5)), desaparece);
            animacionAviso.setOnFinished(evento -> lblAviso.setVisible(false));
            animacionAviso.play();
        });
    }

    // =========================================================
    // IVista — avisos
    // =========================================================

    @Override public void mostrarEsAnfitrion()         { registrar("Sos el anfitrión de la sala."); }
    @Override public void mostrarComienzoDeRonda()     { registrar("¡Comienza la ronda!"); }
    @Override public void mostrarCartaRobada(Carta c)  { registrar("Robaste el " + FormatoVista.carta(c)); }
    @Override public void mostrarJugadaBajada()        { registrar("Jugada bajada correctamente."); }
    @Override public void mostrarDescarte()            { registrar("Descartaste una carta."); }
    @Override public void mostrarEnganche()            { registrar("Carta enganchada."); }
    @Override public void mostrarSinJugadasEnMesa()    { avisar("No hay jugadas en la mesa para enganchar."); }
    @Override public void mostrarAccionCancelada()     { registrar("Acción cancelada."); }
    @Override public void mostrarMazoReciclado()       { registrar("Se acabó el mazo: se mezcló el pozo."); }
    @Override public void mostrarRummy(String nombre)  { avisar("¡¡RUMMY de " + nombre + "!! (puntos x2)"); }
    @Override public void mostrarErrorGuardado()       { avisar("No se pudo guardar la partida en el servidor."); }
    @Override public void mostrarError(String motivo)  { avisar(motivo); }

    @Override
    public void mostrarJugadaAjena(String nombre, Evento evento) {
        registrar(FormatoVista.jugadaAjena(nombre, evento));
    }

    @Override
    public void mostrarErrorConexion(String detalle) {
        avisar("Se perdió la conexión con el servidor. " + detalle);
    }

    @Override
    public void mostrarReglas() {
        // Mientras se leen las reglas, de fondo queda solo el tapete
        Platform.runLater(() -> panelCentral.setVisible(false));
        try {
            VentanaReglas.mostrarYEsperar(stage);
        } catch (IOException e) {
            registrar("No se pudieron abrir las reglas: " + e.getMessage());
        }
    }

    // =========================================================
    // IVista — configuración (diálogos)
    // =========================================================

    @Override
    public String pedirNombre() {
        String nombre = ejecutarEnFxYEsperarStr(() -> {
            while (true) {
                TextInputDialog dialog = new TextInputDialog("Jugador");
                dialog.initOwner(stage);
                dialog.setTitle("Rummy — Ingreso al Lobby");
                dialog.setHeaderText("Ingresá tu nombre para unirte a la partida:");
                dialog.setContentText("Nombre (1-15 caracteres):");
                Optional<String> res = dialog.showAndWait();
                if (res.isPresent() && FormatoVista.nombreValido(res.get().trim())) {
                    return res.get().trim();
                }
            }
        });
        Platform.runLater(() -> stage.setTitle("Rummy — Vista Gráfica (" + nombre + ")"));
        return nombre;
    }

    @Override
    public Modalidad pedirModoJuego() {
        String elegido = ejecutarEnFxYEsperarStr(() -> {
            ChoiceDialog<String> dialog = new ChoiceDialog<>("Exprés", List.of("Trampa", "Exprés", "Puntos"));
            dialog.initOwner(stage);
            dialog.setTitle("Modo de juego");
            dialog.setHeaderText("Seleccione el modo de juego");
            return dialog.showAndWait().orElse("Exprés");
        });
        return switch (elegido) {
            case "Trampa" -> Modalidad.TRAMPA;
            case "Puntos" -> Modalidad.PUNTOS;
            default -> Modalidad.EXPRES;
        };
    }

    @Override
    public int pedirPuntajeLimite() {
        return ejecutarEnFxYEsperarInt(() -> {
            TextInputDialog dialog = new TextInputDialog("100");
            dialog.initOwner(stage);
            dialog.setTitle("Puntaje límite");
            dialog.setHeaderText("Ingrese el puntaje límite para terminar la partida:");
            dialog.setContentText("Límite (1-1000):");
            try {
                int val = Integer.parseInt(dialog.showAndWait().orElse("100").trim());
                return (val >= 1 && val <= 1000) ? val : 100;
            } catch (NumberFormatException e) {
                return 100;
            }
        });
    }

    @Override
    public boolean pedirContinuarPartida(List<String> nombresGuardados) {
        String pregunta = "Hay una partida guardada de: " + String.join(", ", nombresGuardados)
                + "\nSi empezás una nueva, se reemplaza.";
        String respuestaUsuario = ejecutarEnFxYEsperarStr(() -> {
            ButtonType continuar = new ButtonType("Continuar", ButtonBar.ButtonData.YES);
            ButtonType nueva = new ButtonType("Partida nueva", ButtonBar.ButtonData.NO);
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION, pregunta, continuar, nueva);
            alert.initOwner(stage);
            alert.setTitle("Partida guardada");
            alert.setHeaderText("¿Querés continuarla?");
            return alert.showAndWait().orElse(nueva) == continuar ? "si" : "no";
        });
        return "si".equals(respuestaUsuario);
    }

    @Override
    public void esperarListo() {
        esperarBotonDelPanel("Estoy listo");
    }

    // =========================================================
    // IVista — acciones del turno (esperan que el usuario toque algo)
    // =========================================================

    @Override
    public OpcionRobo pedirOpcionRobar() {
        int eleccion = esperarEleccion(Seleccion.MAZO_O_POZO,
                "Tu turno: robá una carta del mazo o del pozo", btnRobarMazo, btnRobarPozo);
        return eleccion == 2 ? OpcionRobo.POZO : OpcionRobo.MAZO;
    }

    @Override
    public Accion pedirAccion() {
        int eleccion = esperarEleccion(Seleccion.NINGUNA,
                "Bajá o enganchá cartas, o descartá una para terminar el turno",
                btnBajar, btnEnganchar, btnDescartar);
        return switch (eleccion) {
            case 2 -> Accion.DESCARTAR;
            case 3 -> Accion.ENGANCHAR;
            default -> Accion.BAJAR;
        };
    }

    @Override
    public List<Integer> pedirCartasABajar(int cantidadCartas) {
        int eleccion = esperarEleccion(Seleccion.VARIAS_CARTAS,
                "Tocá las cartas de la jugada y después Confirmar", btnConfirmar, btnCancelar);
        return eleccion == CANCELADO ? new ArrayList<>() : new ArrayList<>(cartasConfirmadas);
    }

    @Override
    public int pedirCartaADescartar(int cantidadCartas) {
        return esperarEleccion(Seleccion.UNA_CARTA, "Tocá la carta que querés descartar", btnCancelar);
    }

    @Override
    public int pedirCartaAEnganchar(int cantidadCartas) {
        return esperarEleccion(Seleccion.UNA_CARTA, "Tocá la carta que querés enganchar", btnCancelar);
    }

    @Override
    public int pedirJugadaDestino(List<Jugada> jugadasEnMesa) {
        return esperarEleccion(Seleccion.JUGADA, "Tocá la jugada de la mesa donde va la carta", btnCancelar);
    }

    /**
     * Deja tocar lo que corresponde a "modo" y los botones indicados,
     * y espera (en el hilo del controlador) lo que elija el usuario.
     */
    private int esperarEleccion(Seleccion modo, String consigna, Button... botones) {
        CompletableFuture<Integer> eleccion = new CompletableFuture<>();
        Platform.runLater(() -> {
            respuesta = eleccion;
            seleccion = modo;
            cartasElegidas.clear();
            lblEstado.setText(consigna);
            habilitarSolo(botones);
            marcarSeleccionables();
        });
        return eleccion.join();
    }

    /** Termina el pedido en curso con el valor elegido. */
    private void responder(int valor) {
        if (respuesta == null) return;
        CompletableFuture<Integer> eleccion = respuesta;
        respuesta = null;
        seleccion = Seleccion.NINGUNA;
        habilitarSolo();
        marcarSeleccionables();
        eleccion.complete(valor);
    }

    private void elegirCarta(int posicion, ImageView carta) {
        if (seleccion == Seleccion.UNA_CARTA) {
            marcarElegida(carta, true);
            responder(posicion);
        } else if (seleccion == Seleccion.VARIAS_CARTAS) {
            if (cartasElegidas.remove(Integer.valueOf(posicion))) {
                marcarElegida(carta, false);
            } else {
                cartasElegidas.add(posicion);
                marcarElegida(carta, true);
            }
        }
    }

    /** Una carta elegida queda levantada y con brillo dorado. */
    private void marcarElegida(ImageView carta, boolean elegida) {
        carta.getProperties().put(ELEGIDA, elegida);
        carta.setTranslateY(elegida ? SUBIDA_ELEGIDA : 0);
        carta.setEffect(elegida ? EstilosTablero.brilloDorado() : EstilosTablero.sombraCarta());
    }

    private boolean estaElegida(Node carta) {
        return Boolean.TRUE.equals(carta.getProperties().get(ELEGIDA));
    }

    private boolean eligiendoCartas() {
        return seleccion == Seleccion.UNA_CARTA || seleccion == Seleccion.VARIAS_CARTAS;
    }

    /** Resalta lo que se puede tocar según el pedido en curso. */
    private void marcarSeleccionables() {
        for (Node carta : miMano.getChildren()) {
            carta.setCursor(eligiendoCartas() ? Cursor.HAND : Cursor.DEFAULT);
        }
        boolean robando = seleccion == Seleccion.MAZO_O_POZO;
        for (Node pila : List.of(mazo, pozo)) {
            pila.setEffect(robando ? EstilosTablero.brilloDorado() : null);
            pila.setCursor(robando ? Cursor.HAND : Cursor.DEFAULT);
        }
        boolean eligiendoJugada = seleccion == Seleccion.JUGADA;
        for (Node jugada : mesa.getChildren()) {
            jugada.setStyle(eligiendoJugada ? EstilosTablero.JUGADA_ELEGIBLE : EstilosTablero.JUGADA);
            jugada.setCursor(eligiendoJugada ? Cursor.HAND : Cursor.DEFAULT);
        }
    }

    // =========================================================
    // Handlers del FXML
    // =========================================================

    @FXML private void onRobarMazo()  { responder(1); }
    @FXML private void onRobarPozo()  { responder(2); }
    @FXML private void onBajar()      { responder(1); }
    @FXML private void onDescartar()  { responder(2); }
    @FXML private void onEnganchar()  { responder(3); }
    @FXML private void onCancelar()   { responder(CANCELADO); }

    @FXML
    private void onConfirmar() {
        if (cartasElegidas.isEmpty()) {
            avisar("Elegí al menos una carta.");
            return;
        }
        cartasConfirmadas = new ArrayList<>(cartasElegidas);
        responder(1);
    }

    @FXML
    private void onClicMazo() {
        if (seleccion == Seleccion.MAZO_O_POZO) responder(1);
    }

    @FXML
    private void onClicPozo() {
        if (seleccion == Seleccion.MAZO_O_POZO) responder(2);
    }

    // =========================================================
    // IVista — setter
    // =========================================================

    @Override
    public void setControlador(Controlador controlador) {
        this.controlador = controlador;
    }

    // =========================================================
    // Utilidades privadas
    // =========================================================

    private Button[] botonesDeAccion() {
        return new Button[]{btnRobarMazo, btnRobarPozo, btnBajar, btnEnganchar, btnDescartar,
                btnConfirmar, btnCancelar};
    }

    /** Muestra solo los botones indicados; el resto se oculta. */
    private void habilitarSolo(Button... activos) {
        for (Button boton : botonesDeAccion()) {
            boton.setVisible(false);
        }
        for (Button boton : activos) {
            boton.setVisible(true);
        }
    }

    /**
     * Ejecuta una acción en el hilo FX y bloquea el hilo llamador hasta
     * que dicha acción devuelva un entero. Seguro para llamar desde hilos RMI.
     */
    private int ejecutarEnFxYEsperarInt(Callable<Integer> accion) {
        CompletableFuture<Integer> future = new CompletableFuture<>();
        Platform.runLater(() -> {
            try   { future.complete(accion.call()); }
            catch (Exception e) { future.complete(-1); }
        });
        try   { return future.get(); }
        catch (Exception e) { return -1; }
    }

    /** Igual que el anterior pero devuelve String. */
    private String ejecutarEnFxYEsperarStr(Callable<String> accion) {
        CompletableFuture<String> future = new CompletableFuture<>();
        Platform.runLater(() -> {
            try   { future.complete(accion.call()); }
            catch (Exception e) { future.complete(null); }
        });
        try   { return future.get(); }
        catch (Exception e) { return null; }
    }
}
