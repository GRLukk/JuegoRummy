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
import javafx.scene.control.*;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

/**
 * Vista gráfica del juego Rummy.
 *
 * Implementa IVista de dos maneras según el tipo de método:
 *  - Métodos de actualización (mostrar*): usan Platform.runLater() para
 *    actualizar la UI desde cualquier hilo sin bloquear el hilo FX.
 *  - Métodos de entrada bloqueantes (pedir*): usan CompletableFuture para
 *    pedir al hilo FX que muestre un diálogo/habilite botones y bloquear
 *    el hilo de juego (RMI) hasta que el usuario responda.
 *
 * El controlador del FXML se asigna con loader.setController(this) en mostrar(),
 * por eso el FXML NO tiene el atributo fx:controller.
 */
public class VistaGrafica implements IVista {

    // ===== Controles inyectados por FXMLLoader =====
    @FXML private Label   lblJugadorActual;
    @FXML private Label   lblMazo;
    @FXML private Label   lblPozo;
    @FXML private TextArea txtMesa;
    @FXML private TextArea txtMano;
    @FXML private TextArea txtLog;
    @FXML private Button  btnRobarMazo;
    @FXML private Button  btnRobarPozo;
    @FXML private Button  btnBajar;
    @FXML private Button  btnEnganchar;
    @FXML private Button  btnDescartar;

    // ===== Estado interno =====
    private Controlador controlador;
    private Stage stage;

    /**
     * Future activo mientras se espera la respuesta del usuario
     * a través de los botones de acción.
     */
    private volatile CompletableFuture<Integer> respuestaPendiente;

    // =========================================================
    // Inicialización: abrir la ventana
    // =========================================================

    /**
     * Carga el FXML y muestra la ventana de juego.
     * DEBE llamarse desde el hilo FX (p.ej. desde un handler de botón en Menu).
     */
    public void mostrar() throws IOException {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/ar/unlu/rummyfinal/VistaGrafica.fxml"));
        loader.setController(this);   // ← asignar ANTES de load()

        Parent root = loader.load();  // ← inyecta los @FXML

        stage = new Stage();
        stage.setTitle("Rummy — Vista Gráfica");
        stage.setResizable(true);
        stage.setMinWidth(760);
        stage.setMinHeight(500);
        stage.setScene(new Scene(root));
        stage.show();
    }

    // =========================================================
    // IVista — métodos de visualización (no bloqueantes)
    // =========================================================

    @Override
    public void mostrarEstadoJuego(Carta topePozo, int cantidadCartasMazo,
                                    String jugadasEnMesa, Jugador actual) {
        // Capturamos la mano antes del lambda para evitar llamadas RMI dentro de runLater
        List<Carta> mano = actual.getMano();
        String turnoLabel = actual.getNombre()
                + (actual.haBajadoEnTurnosAnteriores() ? "  (ya abrió)" : "  (busca rummy)");
        String manoTexto = construirTextoMano(mano);

        Platform.runLater(() -> {
            lblJugadorActual.setText("Turno: " + turnoLabel);
            lblMazo.setText(cantidadCartasMazo + " cartas");
            lblPozo.setText(topePozo != null ? topePozo.toString() : "vacío");
            txtMesa.setText(jugadasEnMesa);
            txtMano.setText(manoTexto);
        });
    }

    @Override
    public void mostrarMensaje(String mensaje) {
        Platform.runLater(() -> txtLog.appendText(mensaje + "\n"));
    }

    @Override
    public void limpiarConsola() {
        Platform.runLater(() -> txtLog.clear());
    }

    @Override
    public void mostrarPuntajesParciales(List<Jugador> jugadores) {
        // Bloqueamos hasta que el usuario cierre el diálogo
        ejecutarEnFxYEsperar(() -> {
            StringBuilder sb = new StringBuilder();
            for (Jugador j : jugadores) {
                sb.append(String.format("%-15s %d puntos%n",
                        j.getNombre(), j.getPuntajeAcumulado()));
            }
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Fin de ronda");
            alert.setHeaderText("Tabla de puntajes acumulados");
            alert.setContentText(sb.toString());
            alert.showAndWait();
            return null;
        });
    }

    // =========================================================
    // IVista — métodos de configuración (bloqueantes con diálogo)
    // =========================================================

    @Override
    public int pedirModoJuego() {
        return ejecutarEnFxYEsperarInt(() -> {
            ChoiceDialog<String> dialog = new ChoiceDialog<>(
                    "Expres", List.of("Trampa", "Expres", "Puntos"));
            dialog.setTitle("Modo de juego");
            dialog.setHeaderText("Seleccione el modo de juego");
            Optional<String> result = dialog.showAndWait();
            return switch (result.orElse("Expres")) {
                case "Trampa" -> 1;
                case "Puntos" -> 3;
                default       -> 2;
            };
        });
    }

    @Override
    public int pedirPuntajeLimite() {
        return ejecutarEnFxYEsperarInt(() -> {
            TextInputDialog dialog = new TextInputDialog("100");
            dialog.setTitle("Puntaje límite");
            dialog.setHeaderText("Ingrese el puntaje límite para terminar la partida:");
            dialog.setContentText("Límite (1-1000):");
            try {
                int val = Integer.parseInt(
                        dialog.showAndWait().orElse("100").trim());
                return (val >= 1 && val <= 1000) ? val : 100;
            } catch (NumberFormatException e) {
                return 100;
            }
        });
    }

    @Override
    public List<Jugador> pedirDatosJugadores() {
        // En el flujo RMI cada jugador se une individualmente al servidor;
        // este método no se usa normalmente. Se devuelve lista vacía.
        return new ArrayList<>();
    }

    // =========================================================
    // IVista — pedirOpcionRobar / pedirOpcionDescarte
    //          (bloqueantes vía botones)
    // =========================================================

    /**
     * Habilita solo los botones de robar y espera que el usuario haga clic.
     * @return 1 = Robar Mazo, 2 = Robar Pozo
     */
    @Override
    public int pedirOpcionRobar() {
        respuestaPendiente = new CompletableFuture<>();
        Platform.runLater(() -> {
            habilitarSolo(btnRobarMazo, btnRobarPozo);
            txtLog.appendText("→ Elegí de dónde robar.\n");
        });
        return esperarRespuestaInt();
    }

    /**
     * Habilita solo los botones de acción y espera que el usuario haga clic.
     * @return 1 = Bajar Jugada, 2 = Descartar, 3 = Enganchar
     */
    @Override
    public int pedirOpcionDescarte() {
        respuestaPendiente = new CompletableFuture<>();
        Platform.runLater(() -> {
            habilitarSolo(btnBajar, btnEnganchar, btnDescartar);
            txtLog.appendText("→ Elegí tu acción: Bajar, Enganchar o Descartar.\n");
        });
        return esperarRespuestaInt();
    }

    // =========================================================
    // IVista — pedirIndice* (bloqueantes con diálogo de texto)
    // =========================================================

    @Override
    public String pedirIndicesCartasBajada(int cantidadCartas) {
        return ejecutarEnFxYEsperarStr(() -> {
            TextInputDialog dialog = new TextInputDialog("1,2,3");
            dialog.setTitle("Bajar jugada");
            dialog.setHeaderText(
                    "Ingresá los índices de las cartas a bajar\n(del 1 al "
                    + cantidadCartas + "), separados por coma:");
            return dialog.showAndWait().orElse(null);
        });
    }

    @Override
    public int pedirIndiceCartaDescarte(int cantidadCartas) {
        return ejecutarEnFxYEsperarInt(() -> {
            TextInputDialog dialog = new TextInputDialog("1");
            dialog.setTitle("Descartar carta");
            dialog.setHeaderText(
                    "Ingresá el índice de la carta a descartar (1 a " + cantidadCartas + "):");
            try {
                return Integer.parseInt(
                        dialog.showAndWait().orElse("1").trim());
            } catch (NumberFormatException e) {
                return 1;
            }
        });
    }

    @Override
    public int pedirIndiceJugadaObjetivo(List<Jugada> jugadasEnMesa) {
        return ejecutarEnFxYEsperarInt(() -> {
            List<String> opciones = new ArrayList<>();
            for (int i = 0; i < jugadasEnMesa.size(); i++) {
                opciones.add((i + 1) + ". " + jugadasEnMesa.get(i).toString());
            }
            ChoiceDialog<String> dialog = new ChoiceDialog<>(opciones.get(0), opciones);
            dialog.setTitle("Enganchar carta");
            dialog.setHeaderText("Seleccioná la jugada donde querés enganchar tu carta:");
            Optional<String> result = dialog.showAndWait();
            return result.map(s -> opciones.indexOf(s) + 1).orElse(1);
        });
    }

    // =========================================================
    // Handlers de botones FXML
    // =========================================================

    @FXML private void onRobarMazo()  { deshabilitarTodos(); completar(1); }
    @FXML private void onRobarPozo()  { deshabilitarTodos(); completar(2); }
    @FXML private void onBajar()      { deshabilitarTodos(); completar(1); }
    @FXML private void onDescartar()  { deshabilitarTodos(); completar(2); }
    @FXML private void onEnganchar()  { deshabilitarTodos(); completar(3); }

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

    /** Habilita exactamente los botones indicados; deshabilita el resto. */
    private void habilitarSolo(Button... activos) {
        Button[] todos = {btnRobarMazo, btnRobarPozo, btnBajar, btnEnganchar, btnDescartar};
        for (Button b : todos) b.setDisable(true);
        for (Button b : activos) b.setDisable(false);
    }

    /** Deshabilita todos los botones de acción. */
    private void deshabilitarTodos() {
        Button[] todos = {btnRobarMazo, btnRobarPozo, btnBajar, btnEnganchar, btnDescartar};
        for (Button b : todos) b.setDisable(true);
    }

    /** Completa el future activo con el valor entero dado. */
    private void completar(int valor) {
        if (respuestaPendiente != null && !respuestaPendiente.isDone()) {
            respuestaPendiente.complete(valor);
        }
    }

    /** Bloquea el hilo llamador hasta que se complete respuestaPendiente. */
    private int esperarRespuestaInt() {
        try {
            return respuestaPendiente.get();
        } catch (InterruptedException | ExecutionException e) {
            Thread.currentThread().interrupt();
            return 1;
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

    /** Igual que el anterior pero sin valor de retorno. */
    private void ejecutarEnFxYEsperar(Callable<Void> accion) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        Platform.runLater(() -> {
            try   { accion.call(); future.complete(null); }
            catch (Exception e) { future.complete(null); }
        });
        try   { future.get(); }
        catch (Exception ignored) {}
    }

    /** Construye la cadena numerada de la mano del jugador. */
    private String construirTextoMano(List<Carta> mano) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mano.size(); i++) {
            sb.append(String.format("  %2d.  %s%n", i + 1, mano.get(i)));
        }
        return sb.toString();
    }
}

