package ar.unlu.rummyfinal.vista;

import ar.unlu.rummyfinal.controlador.Controlador;
import ar.unlu.rummyfinal.modelo.Carta;
import ar.unlu.rummyfinal.modelo.Evento;
import ar.unlu.rummyfinal.modelo.Jugada;
import ar.unlu.rummyfinal.modelo.Jugador;
import ar.unlu.rummyfinal.modelo.Modalidad;
import ar.unlu.rummyfinal.modelo.PuntajeRanking;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Vista de consola: una ventana con aspecto de terminal.
 *
 * El hilo de JavaFX pone en una cola cada línea que el usuario envía y el hilo
 * del juego la saca con take(), que espera hasta que haya una.
 * Dos líneas no van a la cola: "empate", que propone un empate en cualquier momento,
 * y la respuesta a un empate propuesto por otro.
 */
public class VistaConsola implements IVista {

    @FXML private Label lblTitulo;
    @FXML private TextArea txtOutput;
    @FXML private TextField txtInput;
    @FXML private Button btnSalir;

    private final BlockingQueue<String> entradas = new LinkedBlockingQueue<>();
    private Stage stage;
    private Controlador controlador;
    /** Espera la respuesta (s/n) a un empate propuesto; null si no hay ninguno. */
    private volatile CompletableFuture<Boolean> respuestaEmpate;
    private volatile boolean partidaTerminada = false;

    /** Carga y muestra la ventana. Debe llamarse desde el hilo de JavaFX. */
    public void mostrar() throws IOException {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/ar/unlu/rummyfinal/VentanaConsola.fxml"));
        loader.setController(this);
        Parent root = loader.load();

        stage = new Stage();
        stage.setTitle("Rummy — Consola");
        stage.setMinWidth(500);
        stage.setMinHeight(350);
        stage.setScene(new Scene(root));
        stage.setOnCloseRequest(evento -> controlador.salir());
        stage.show();
        txtInput.requestFocus();
    }

    @FXML
    private void onEnviar() {
        String linea = txtInput.getText().trim();
        txtOutput.appendText("❯ " + linea + "\n");
        txtInput.clear();

        CompletableFuture<Boolean> pregunta = respuestaEmpate;
        if (pregunta != null) {
            contestarEmpate(pregunta, linea);
        } else if (linea.equalsIgnoreCase("empate")) {
            controlador.proponerEmpate();
        } else {
            entradas.add(linea);
        }
    }

    private void contestarEmpate(CompletableFuture<Boolean> pregunta, String linea) {
        if (linea.equalsIgnoreCase("s") || linea.equalsIgnoreCase("n")) {
            boolean acepto = linea.equalsIgnoreCase("s");
            respuestaEmpate = null;
            pregunta.complete(acepto);
            if (acepto) {
                escribir(">>> Aceptaste. Esperando la respuesta de los demás...");
            }
        } else {
            escribir(">>> Respondé s (aceptar) o n (rechazar).");
        }
    }

    @Override
    public void mostrarReglas() {
        try {
            VentanaReglas.mostrarYEsperar(stage);
        } catch (IOException e) {
            escribir(">>> No se pudieron abrir las reglas: " + e.getMessage());
        }
    }

    //----- ENTRADA Y SALIDA -----
    private void escribir(String texto) {
        Platform.runLater(() -> txtOutput.appendText(texto + "\n"));
    }

    private void limpiar() {
        Platform.runLater(() -> txtOutput.clear());
    }

    private String leerLinea() {
        if (partidaTerminada) {
            return ""; // la partida se cortó: no se espera nada más
        }
        try {
            return entradas.take();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Se interrumpió la lectura", e);
        }
    }

    /** Devuelve el número escrito, o CANCELADO si no es un número del 1 al máximo. */
    private int aNumero(String texto, int maximo) {
        try {
            int numero = Integer.parseInt(texto.trim());
            return (numero >= 1 && numero <= maximo) ? numero : CANCELADO;
        } catch (NumberFormatException e) {
            return CANCELADO;
        }
    }

    private int pedirNumero(String mensaje, int maximo) {
        while (true) {
            escribir(mensaje);
            int numero = aNumero(leerLinea(), maximo);
            if (numero != CANCELADO || partidaTerminada) {
                return numero;
            }
            escribir(">>> Error: ingresá un número del 1 al " + maximo + ".");
        }
    }

    /** Pide una opción de una lista numerada; con Enter vacío se cancela. */
    private int pedirPosicion(String mensaje, int cantidad) {
        if (partidaTerminada) {
            return CANCELADO;
        }
        while (true) {
            escribir(mensaje + " (1 a " + cantidad + ", Enter para cancelar): ");
            String linea = leerLinea();
            if (linea.isEmpty()) {
                return CANCELADO;
            }
            int numero = aNumero(linea, cantidad);
            if (numero != CANCELADO) {
                return numero - 1;
            }
            escribir(">>> Error: ingresá un número del 1 al " + cantidad + ".");
        }
    }

    //----- PEDIDOS -----
    @Override
    public void setControlador(Controlador controlador) {
        this.controlador = controlador;
    }

    @Override
    public String pedirNombre() {
        escribir("===========================================================================================");
        escribir("==========                      ¡BIENVENIDO AL JUEGO RUMMY!                      ==========");
        escribir("===========================================================================================");
        escribir("Ingresá tu nombre (letras o números, 1-15 caracteres): ");
        String nombre = leerLinea();
        while (!FormatoVista.nombreValido(nombre)) {
            escribir("Nombre inválido. Intentá nuevamente: ");
            nombre = leerLinea();
        }
        String titulo = "Rummy — Consola  (" + nombre + ")";
        Platform.runLater(() -> {
            stage.setTitle(titulo);
            lblTitulo.setText(titulo);
        });
        return nombre;
    }

    @Override
    public Modalidad pedirModoJuego() {
        escribir("Ingresá el modo en el que querés jugar ");
        return switch (pedirNumero("[1: Trampa | 2: Exprés | 3: Puntos]: ", 3)) {
            case 1 -> Modalidad.TRAMPA;
            case 3 -> Modalidad.PUNTOS;
            default -> Modalidad.EXPRES;
        };
    }

    @Override
    public boolean pedirContinuarPartida(List<String> nombresGuardados) {
        escribir("Hay una partida guardada de: " + String.join(", ", nombresGuardados));
        escribir("1. Continuarla");
        escribir("2. Empezar una nueva (se reemplaza la guardada)");
        return pedirNumero("Opción: ", 2) == 1;
    }

    @Override
    public int pedirPuntajeLimite() {
        return pedirNumero("Ingresá el puntaje límite para terminar el juego (1-1000): ", 1000);
    }

    @Override
    public void esperarListo() {
        leerLinea();
    }

    @Override
    public boolean pedirRobarDelPozo() {
        escribir("\nElegí de dónde robar:");
        escribir("1. Robar del Mazo");
        escribir("2. Robar del Pozo (Descarte)");
        return pedirNumero("Opción: ", 2) == 2;
    }

    @Override
    public Accion pedirAccion() {
        escribir("\nElegí una acción:");
        escribir("1. Bajar juego");
        escribir("2. Descartar y terminar turno");
        escribir("3. Enganchar carta en una jugada de la mesa");
        return switch (pedirNumero("Opción: ", 3)) {
            case 1 -> Accion.BAJAR;
            case 2 -> Accion.DESCARTAR;
            default -> Accion.ENGANCHAR;
        };
    }

    @Override
    public List<Integer> pedirCartasABajar(int cantidadCartas) {
        while (true) {
            escribir("Ingresá las cartas separadas por coma (ej: 1,2,3), Enter para cancelar:");
            String linea = leerLinea();
            List<Integer> posiciones = new ArrayList<>();
            if (linea.isEmpty()) {
                return posiciones;
            }
            for (String parte : linea.split(",")) {
                int numero = aNumero(parte, cantidadCartas);
                if (numero == CANCELADO) {
                    posiciones.clear();
                    break;
                }
                posiciones.add(numero - 1);
            }
            if (!posiciones.isEmpty()) {
                return posiciones;
            }
            escribir(">>> Error: usá números del 1 al " + cantidadCartas + " separados por coma.");
        }
    }

    @Override
    public int pedirCartaADescartar(int cantidadCartas) {
        return pedirPosicion("Carta a descartar", cantidadCartas);
    }

    @Override
    public int pedirCartaAEnganchar(int cantidadCartas) {
        return pedirPosicion("Carta de tu mano a enganchar", cantidadCartas);
    }

    @Override
    public int pedirJugadaDestino(List<Jugada> jugadasEnMesa) {
        escribir("\n--- SELECCIONÁ DÓNDE ENGANCHAR ---");
        for (int i = 0; i < jugadasEnMesa.size(); i++) {
            escribir((i + 1) + ". " + FormatoVista.jugada(jugadasEnMesa.get(i)));
        }
        return pedirPosicion("Jugada destino", jugadasEnMesa.size());
    }

    @Override
    public boolean pedirRespuestaEmpate(String nombreQuienPropone) {
        CompletableFuture<Boolean> pregunta = new CompletableFuture<>();
        respuestaEmpate = pregunta;
        escribir("\n******************************************************************************************");
        escribir("  El jugador " + nombreQuienPropone + " propone un empate.");
        escribir("  Si todos aceptan, la partida termina sin ganador.");
        escribir("  ¿Aceptás? (s / n)");
        escribir("*******************************************************************************************");
        return pregunta.join();
    }

    //----- PANTALLAS -----
    @Override
    public void mostrarLobby(List<Jugador> jugadores, int miIndice, List<String> nombresEsperados,
                             List<PuntajeRanking> ranking) {
        limpiar();
        escribir(FormatoVista.lobby(jugadores, miIndice, nombresEsperados, ranking));
        escribir(jugadores.get(miIndice).isListo()
                ? ">>> Estás LISTO. Esperando a los demás jugadores..."
                : "Presioná ENTER cuando estés LISTO para empezar la partida...");
    }

    private void mostrarMesa(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores) {
        limpiar();
        escribir("-------------------------------------------------------------------------------------------");
        escribir("                                ESTADO DE LA MESA:");
        escribir("Pozo de descarte (visible): "
                + (topePozo != null ? FormatoVista.carta(topePozo) : "[Vacío]"));
        escribir("Cartas restantes en Mazo: " + cartasEnMazo);
        escribir(FormatoVista.mesa(jugadores));
        escribir("-------------------------------------------------------------------------------------------");
    }

    @Override
    public void mostrarMiTurno(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores, int miIndice) {
        Jugador yo = jugadores.get(miIndice);
        mostrarMesa(topePozo, cartasEnMazo, jugadores);
        escribir(yo.haBajadoEnTurnosAnteriores() ? "(Ya abrió)" : "(Busca Rummy)");
        escribir("----- TURNO DE: " + yo.getNombre() + " -----");
        escribir(FormatoVista.mano(yo.getMano()));
    }

    @Override
    public void mostrarEsperandoTurno(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores,
                                      int miIndice, int indiceJugadorActual) {
        mostrarMesa(topePozo, cartasEnMazo, jugadores);
        escribir("Tu mano:");
        escribir(FormatoVista.mano(jugadores.get(miIndice).getMano()));
        escribir("⏳ Esperando el turno de " + jugadores.get(indiceJugadorActual).getNombre() + "...");
    }

    @Override
    public void mostrarPuntajesParciales(List<Jugador> jugadores) {
        escribir("\n==========      FIN DE LA RONDA - TABLA DE PUNTOS      ==========");
        escribir(FormatoVista.puntajes(jugadores));
        escribir("Presioná Enter para continuar...");
        leerLinea();
    }

    @Override
    public void mostrarGanador(String nombre, List<PuntajeRanking> ranking) {
        limpiar();
        escribir("===========================================================================================");
        escribir("==========           ¡El juego terminó! El ganador es: " + nombre + "         ==========");
        escribir("===========================================================================================");
        escribir(FormatoVista.ranking(ranking));
        despedir();
    }

    /** Fin del juego: se despide y aparece el botón para cerrar. */
    private void despedir() {
        escribir("========== GRACIAS POR JUGAR AL RUMMY, VUELVA PRONTO ==========");
        Platform.runLater(() -> btnSalir.setVisible(true));
    }

    @FXML
    private void onSalir() {
        controlador.salir();
    }

    //----- AVISOS -----
    @Override
    public void mostrarEsAnfitrion() {
        escribir(">>> Sos el anfitrión de la sala.");
    }

    @Override
    public void mostrarComienzoDeRonda() {
        escribir(">>> ¡Comienza la ronda! (Escribí \"empate\" en cualquier momento para proponer un empate)");
    }

    @Override
    public void mostrarCartaRobada(Carta carta) {
        escribir(">>> Robaste un " + FormatoVista.carta(carta));
    }

    @Override
    public void mostrarJugadaBajada() {
        escribir(">>> Jugada bajada correctamente.");
    }

    @Override
    public void mostrarDescarte() {
        escribir(">>> Has descartado correctamente.");
    }

    @Override
    public void mostrarEnganche() {
        escribir(">>> Carta enganchada exitosamente.");
    }

    @Override
    public void mostrarSinJugadasEnMesa() {
        escribir(">>> No hay jugadas en la mesa para enganchar.");
    }

    @Override
    public void mostrarAccionCancelada() {
        escribir(">>> Acción cancelada.");
    }

    @Override
    public void mostrarJugadaAjena(String nombre, Evento evento) {
        escribir(FormatoVista.jugadaAjena(nombre, evento));
    }

    @Override
    public void mostrarMazoReciclado() {
        escribir(">>> Se acabó el mazo: se mezcló el pozo para armar uno nuevo.");
    }

    @Override
    public void mostrarErrorGuardado() {
        escribir(">>> No se pudo guardar en el servidor.");
    }

    @Override
    public void mostrarRummy(String nombre) {
        escribir(">>> ¡¡RUMMY de " + nombre + "!! (Puntos x2)");
    }

    //----- EMPATE -----
    @Override
    public void mostrarEsperandoRespuestasEmpate() {
        escribir(">>> Propusiste un empate. Esperando la respuesta de los demás...");
    }

    @Override
    public void mostrarEmpateRechazado(String nombreQuienRechazo) {
        cerrarPreguntaEmpate();
        escribir(">>> " + nombreQuienRechazo + " rechazó el empate. La partida sigue.");
    }

    @Override
    public void mostrarEmpate(List<PuntajeRanking> ranking) {
        cortarPartida();
        escribir("===========================================================================================");
        escribir("==========                  ¡EMPATE! Todos aceptaron el empate                   ==========");
        escribir("==========        La partida terminó sin ganador y no se sumaron puntos         ==========");
        escribir("===========================================================================================");
        escribir(FormatoVista.ranking(ranking));
        despedir();
    }

    @Override
    public void mostrarPartidaSuspendida(String motivo) {
        cortarPartida();
        escribir("===========================================================================================");
        escribir("========== " + motivo);
        escribir("========== La partida quedó guardada: reinicien el servidor y elijan continuarla ==========");
        escribir("===========================================================================================");
        despedir();
    }

    /** Deja de esperar respuestas y limpia la pantalla para el mensaje final. */
    private void cortarPartida() {
        partidaTerminada = true;
        cerrarPreguntaEmpate();
        entradas.add(""); // despierta al turno si estaba esperando una línea
        limpiar();
    }

    /** Si quedó una pregunta de empate sin contestar, ya no hace falta. */
    private void cerrarPreguntaEmpate() {
        CompletableFuture<Boolean> pregunta = respuestaEmpate;
        respuestaEmpate = null;
        if (pregunta != null) {
            pregunta.complete(false);
        }
    }

    @Override
    public void mostrarError(String motivo) {
        escribir(">>> " + motivo);
    }

    @Override
    public void mostrarErrorConexion(String detalle) {
        escribir("ERROR: Se perdió la conexión con el servidor. " + detalle);
    }
}
