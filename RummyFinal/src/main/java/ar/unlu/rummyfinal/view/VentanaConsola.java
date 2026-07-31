package ar.unlu.rummyfinal.view;

import ar.unlu.rummyfinal.controller.Controlador;
import ar.unlu.rummyfinal.model.Carta;
import ar.unlu.rummyfinal.model.Jugada;
import ar.unlu.rummyfinal.model.Jugador;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * VentanaConsola — ventana JavaFX que emula una terminal de texto.
 *
 * Arquitectura de redirección de I/O:
 *
 *   ┌──────────────────────────────────────────────────┐
 *   │  Hilo de juego (RMI callback)                    │
 *   │                                                  │
 *   │  vistaConsola.mostrarMensaje("hola")             │
 *   │    → out.println("hola")          (PrintStream)  │
 *   │      → TextAreaOutputStream.flush()              │
 *   │        → Platform.runLater → txtOutput.append()  │
 *   │                                                  │
 *   │  vistaConsola.pedirOpcionRobar()                 │
 *   │    → sc.nextLine()   (Scanner)                   │
 *   │      → LineQueue.read()  ←─── BLOQUEA ───┐       │
 *   └───────────────────────────────────────────┼──────┘
 *                                               │
 *   ┌──── Hilo FX ──────────────────────────────┼──────┐
 *   │  Usuario escribe "1" y presiona Enter     │       │
 *   │  onEnviar() → lineQueue.submitLine("1") ──┘       │
 *   │  txtOutput.appendText("> 1\n")                    │
 *   └──────────────────────────────────────────────────┘
 *
 * VistaConsola nunca sabe que habla con JavaFX; sigue usando
 * Scanner y PrintStream como si fuera la terminal real.
 */
public class VentanaConsola implements IVista {

    // ===== Controles FXML =====
    @FXML private Label    lblTitulo;
    @FXML private TextArea txtOutput;
    @FXML private TextField txtInput;

    // ===== Estado interno =====
    private Stage        stage;
    private VistaConsola vistaConsola;
    private LineQueue    lineQueue;

    // =========================================================
    // Abrir la ventana
    // =========================================================

    /**
     * Carga el FXML, inicializa los flujos de I/O personalizados y
     * crea el VistaConsola interno que usará esos flujos.
     * DEBE llamarse desde el hilo FX.
     *
     * @param titulo nombre del jugador (para el título de la ventana)
     */
    public void mostrar(String titulo) throws IOException {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/ar/unlu/rummyfinal/VentanaConsola.fxml"));
        loader.setController(this);     // ← ANTES de load()
        Parent root = loader.load();    // ← inyecta @FXML

        // Título de la ventana
        lblTitulo.setText("Rummy — Consola  (" + titulo + ")");

        stage = new Stage();
        stage.setTitle("Rummy — Consola  (" + titulo + ")");
        stage.setResizable(true);
        stage.setMinWidth(500);
        stage.setMinHeight(350);
        stage.setScene(new Scene(root));
        stage.show();

        // ---- Cola bloqueante para la entrada del usuario ----
        lineQueue = new LineQueue();

        // ---- OutputStream que escribe en el TextArea ----
        OutputStream textOut = new TextAreaOutputStream(txtOutput);
        PrintStream printStream = new PrintStream(textOut, /*autoFlush=*/true, StandardCharsets.UTF_8);

        // ---- VistaConsola interna con I/O redirigida ----
        vistaConsola = new VistaConsola(lineQueue, printStream);
    }

    /** Sobrecarga sin título (usa título genérico). */
    public void mostrar() throws IOException {
        mostrar("Jugador");
    }

    // =========================================================
    // Handler de botón FXML  (Enter en TextField o clic en Enviar)
    // =========================================================

    @FXML
    private void onEnviar() {
        String linea = txtInput.getText();
        if (linea == null) linea = "";
        final String lineaFinal = linea;

        // Mostrar el eco en el output ("> lo_que_escribió")
        Platform.runLater(() -> txtOutput.appendText("❯ " + lineaFinal + "\n"));

        // Entregar la línea al hilo de juego que está bloqueado esperando
        lineQueue.submitLine(lineaFinal);

        // Limpiar el campo de entrada
        txtInput.clear();
    }

    // =========================================================
    // IVista — delegar todo a vistaConsola
    // =========================================================

    @Override public List<Jugador> pedirDatosJugadores()                         { return vistaConsola.pedirDatosJugadores(); }
    @Override public int           pedirPuntajeLimite()                           { return vistaConsola.pedirPuntajeLimite(); }
    @Override public int           pedirModoJuego()                               { return vistaConsola.pedirModoJuego(); }
    @Override public int           pedirOpcionRobar()                             { return vistaConsola.pedirOpcionRobar(); }
    @Override public int           pedirOpcionDescarte()                          { return vistaConsola.pedirOpcionDescarte(); }
    @Override public String        pedirIndicesCartasBajada(int n)                { return vistaConsola.pedirIndicesCartasBajada(n); }
    @Override public int           pedirIndiceCartaDescarte(int n)                { return vistaConsola.pedirIndiceCartaDescarte(n); }
    @Override public int           pedirIndiceJugadaObjetivo(List<Jugada> j)      { return vistaConsola.pedirIndiceJugadaObjetivo(j); }
    @Override public void          mostrarMensaje(String s)                       { vistaConsola.mostrarMensaje(s); }
    @Override public void          mostrarPuntajesParciales(List<Jugador> j)      { vistaConsola.mostrarPuntajesParciales(j); }
    @Override public void          setControlador(Controlador c)                  { vistaConsola.setControlador(c); }

    @Override
    public void mostrarEstadoJuego(Carta topePozo, int cantMazo,
                                   String jugadasMesa, Jugador actual) {
        vistaConsola.mostrarEstadoJuego(topePozo, cantMazo, jugadasMesa, actual);
    }

    /**
     * En la ventana, "limpiar consola" muestra un separador visual
     * y espera Enter en lugar de imprimir 50 líneas en blanco.
     */
    @Override
    public void limpiarConsola() {
        vistaConsola.mostrarMensaje("\n" + "─".repeat(55));
        vistaConsola.mostrarMensaje("  Presiona Enter para continuar al siguiente turno...");
        vistaConsola.mostrarMensaje("─".repeat(55) + "\n");
        // El bloqueo lo hace vistaConsola al llamar sc.nextLine() internamente
        // (definido en el override de limpiarConsola en VistaConsola)
    }

    // =========================================================
    // Clase interna: InputStream que bloquea en una BlockingQueue
    // =========================================================

    /**
     * InputStream personalizado cuya fuente es una LinkedBlockingQueue.
     *
     * El hilo FX llama a {@link #submitLine(String)} cuando el usuario envía texto.
     * El hilo de juego llama a {@link #read()} (a través de Scanner), que bloquea
     * hasta que haya datos disponibles.
     */
    public static class LineQueue extends InputStream {

        private final LinkedBlockingQueue<String> cola = new LinkedBlockingQueue<>();
        private byte[] lineaActual = null;
        private int pos = 0;

        /** Llamado desde el hilo FX: entrega una línea al hilo de juego. */
        public void submitLine(String linea) {
            cola.offer(linea + "\n");   // siempre terminamos con '\n' para Scanner
        }

        /**
         * Lectura byte a byte.
         * Si el buffer actual está agotado, bloquea hasta que llegue la
         * próxima línea via {@link #submitLine(String)}.
         */
        @Override
        public int read() throws java.io.IOException {
            if (lineaActual == null || pos >= lineaActual.length) {
                try {
                    String linea = cola.take();                     // BLOQUEA aquí
                    lineaActual = linea.getBytes(StandardCharsets.UTF_8);
                    pos = 0;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new java.io.IOException("LineQueue interrupted", e);
                }
            }
            return lineaActual[pos++] & 0xFF;
        }
    }

    // =========================================================
    // Clase interna: OutputStream que escribe en el TextArea
    // =========================================================

    /**
     * OutputStream personalizado que acumula texto en un buffer y,
     * al recibir un flush(), lo vuelca en el TextArea via Platform.runLater().
     *
     * La clase PrintStream llama a flush() automáticamente después de cada
     * println() cuando se crea con autoFlush=true.
     */
    private static class TextAreaOutputStream extends OutputStream {

        private final TextArea   area;
        private final StringBuilder buffer = new StringBuilder();

        TextAreaOutputStream(TextArea area) {
            this.area = area;
        }

        @Override
        public void write(int b) {
            buffer.append((char) b);
        }

        @Override
        public void write(byte[] b, int off, int len) {
            buffer.append(new String(b, off, len, StandardCharsets.UTF_8));
        }

        @Override
        public void flush() {
            if (buffer.length() == 0) return;
            final String texto = buffer.toString();
            buffer.setLength(0);
            Platform.runLater(() -> {
                area.appendText(texto);
                area.setScrollTop(Double.MAX_VALUE);    // auto-scroll al final
            });
        }
    }
}
