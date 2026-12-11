package ar.unlu.rummyfinal.view;

import ar.unlu.rummyfinal.controller.Controlador;
import ar.unlu.rummyfinal.model.Carta;
import ar.unlu.rummyfinal.model.Evento;
import ar.unlu.rummyfinal.model.Jugada;
import ar.unlu.rummyfinal.model.Jugador;
import ar.unlu.rummyfinal.model.Modalidad;
import ar.unlu.rummyfinal.model.PuntajeRanking;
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
    // IVista — pantallas (no bloqueantes)
    // =========================================================

    @Override
    public void mostrarMiTurno(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores, int miIndice) {
        Jugador yo = jugadores.get(miIndice);
        String turno = "Turno: " + yo.getNombre()
                + (yo.haBajadoEnTurnosAnteriores() ? "  (ya abrió)" : "  (busca rummy)");
        actualizarTablero(turno, topePozo, cartasEnMazo, jugadores, yo);
    }

    @Override
    public void mostrarEsperandoTurno(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores,
                                      int miIndice, int indiceJugadorActual) {
        String turno = "Esperando turno de: " + jugadores.get(indiceJugadorActual).getNombre();
        Platform.runLater(this::deshabilitarTodos);
        actualizarTablero(turno, topePozo, cartasEnMazo, jugadores, jugadores.get(miIndice));
    }

    private void actualizarTablero(String turno, Carta topePozo, int cartasEnMazo,
                                   List<Jugador> jugadores, Jugador yo) {
        String pozo = topePozo != null ? FormatoVista.carta(topePozo) : "vacío";
        String mesa = FormatoVista.mesa(jugadores);
        String mano = FormatoVista.mano(yo.getMano());

        Platform.runLater(() -> {
            lblJugadorActual.setText(turno);
            lblMazo.setText(cartasEnMazo + " cartas");
            lblPozo.setText(pozo);
            txtMesa.setText(mesa);
            txtMano.setText(mano);
        });
    }

    @Override
    public void mostrarLobby(List<Jugador> jugadores, int miIndice, List<String> nombresEsperados,
                             List<PuntajeRanking> ranking) {
        String texto = FormatoVista.lobby(jugadores, miIndice, nombresEsperados, ranking);
        Platform.runLater(() -> {
            deshabilitarTodos();
            lblJugadorActual.setText("Sala de espera");
            txtMesa.setText(texto);
        });
    }

    @Override
    public void mostrarPuntajesParciales(List<Jugador> jugadores) {
        String tabla = FormatoVista.puntajes(jugadores);
        // Bloqueamos hasta que el usuario cierre el diálogo
        ejecutarEnFxYEsperar(() -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Fin de ronda");
            alert.setHeaderText("Tabla de puntajes acumulados");
            alert.setContentText(tabla);
            alert.showAndWait();
            return null;
        });
    }

    @Override
    public void mostrarGanador(String nombre, List<PuntajeRanking> ranking) {
        String tabla = FormatoVista.ranking(ranking);
        Platform.runLater(() -> {
            deshabilitarTodos();
            txtMesa.setText(tabla);
            lblJugadorActual.setText("¡El juego terminó! Ganador: " + nombre);
        });
        registrar("¡El juego terminó! El ganador es: " + nombre + ". ¡Gracias por jugar!");
    }

    // =========================================================
    // IVista — avisos (van al panel de mensajes)
    // =========================================================

    private void registrar(String mensaje) {
        Platform.runLater(() -> txtLog.appendText(mensaje + "\n"));
    }

    @Override public void mostrarEsAnfitrion()         { registrar("Sos el anfitrión de la sala."); }
    @Override public void mostrarComienzoDeRonda()     { registrar("¡Comienza la ronda!"); }
    @Override public void mostrarCartaRobada(Carta c)  { registrar("Robaste un " + FormatoVista.carta(c)); }
    @Override public void mostrarJugadaBajada()        { registrar("Jugada bajada correctamente."); }
    @Override public void mostrarDescarte()            { registrar("Has descartado correctamente."); }
    @Override public void mostrarEnganche()            { registrar("Carta enganchada exitosamente."); }
    @Override public void mostrarSinJugadasEnMesa()    { registrar("No hay jugadas en la mesa para enganchar."); }
    @Override public void mostrarAccionCancelada()     { registrar("Acción cancelada."); }
    @Override public void mostrarMazoReciclado()       { registrar("Se acabó el mazo: se mezcló el pozo."); }
    @Override public void mostrarRummy(String nombre)  { registrar("¡¡RUMMY de " + nombre + "!! (Puntos x2)"); }
    @Override public void mostrarErrorGuardado()       { registrar("ERROR: no se pudo guardar en el servidor."); }
    @Override public void mostrarError(String motivo)  { registrar(">>> " + motivo); }

    @Override
    public void mostrarJugadaAjena(String nombre, Evento evento) {
        registrar(FormatoVista.jugadaAjena(nombre, evento));
    }

    @Override
    public void mostrarErrorConexion(String detalle) {
        registrar("ERROR: Se perdió la conexión con el servidor. " + detalle);
    }

    // =========================================================
    // IVista — configuración (bloqueantes con diálogo)
    // =========================================================

    @Override
    public String pedirNombre() {
        String nombre = ejecutarEnFxYEsperarStr(() -> {
            while (true) {
                TextInputDialog dialog = new TextInputDialog("Jugador");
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
        String respuesta = ejecutarEnFxYEsperarStr(() -> {
            ButtonType continuar = new ButtonType("Continuar", ButtonBar.ButtonData.YES);
            ButtonType nueva = new ButtonType("Partida nueva", ButtonBar.ButtonData.NO);
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION, pregunta, continuar, nueva);
            alert.setTitle("Partida guardada");
            alert.setHeaderText("¿Querés continuarla?");
            return alert.showAndWait().orElse(nueva) == continuar ? "si" : "no";
        });
        return "si".equals(respuesta);
    }

    @Override
    public void esperarListo() {
        ejecutarEnFxYEsperar(() -> {
            ButtonType btnListo = new ButtonType("Estoy Listo", ButtonBar.ButtonData.OK_DONE);
            Alert alert = new Alert(Alert.AlertType.INFORMATION,
                    "Presioná 'Estoy Listo' cuando quieras comenzar la partida.\n"
                    + "El juego iniciará automáticamente cuando todos los jugadores estén listos (mínimo 2).",
                    btnListo);
            alert.setTitle("Sala de espera (Lobby)");
            alert.setHeaderText("Esperando para iniciar la partida");
            alert.showAndWait();
            return null;
        });
    }

    // =========================================================
    // IVista — acciones del turno (bloqueantes vía botones)
    // =========================================================

    @Override
    public OpcionRobo pedirOpcionRobar() {
        respuestaPendiente = new CompletableFuture<>();
        Platform.runLater(() -> {
            habilitarSolo(btnRobarMazo, btnRobarPozo);
            txtLog.appendText("→ Elegí de dónde robar.\n");
        });
        return esperarRespuestaInt() == 2 ? OpcionRobo.POZO : OpcionRobo.MAZO;
    }

    @Override
    public Accion pedirAccion() {
        respuestaPendiente = new CompletableFuture<>();
        Platform.runLater(() -> {
            habilitarSolo(btnBajar, btnEnganchar, btnDescartar);
            txtLog.appendText("→ Elegí tu acción: Bajar, Enganchar o Descartar.\n");
        });
        return switch (esperarRespuestaInt()) {
            case 2 -> Accion.DESCARTAR;
            case 3 -> Accion.ENGANCHAR;
            default -> Accion.BAJAR;
        };
    }

    // =========================================================
    // IVista — elección de cartas (bloqueantes con diálogo)
    // =========================================================

    @Override
    public List<Integer> pedirCartasABajar(int cantidadCartas) {
        List<Integer> posiciones = new ArrayList<>();
        String error = "";
        while (true) {
            String entrada = pedirTexto("Bajar jugada", error
                    + "Ingresá las cartas a bajar (del 1 al " + cantidadCartas + "), separadas por coma:");
            if (entrada == null || entrada.isBlank()) {
                return posiciones;
            }
            for (String parte : entrada.split(",")) {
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
            error = "Entrada inválida.\n";
        }
    }

    @Override
    public int pedirCartaADescartar(int cantidadCartas) {
        return pedirPosicion("Descartar carta", "Carta a descartar", cantidadCartas);
    }

    @Override
    public int pedirCartaAEnganchar(int cantidadCartas) {
        return pedirPosicion("Enganchar carta", "Carta de tu mano a enganchar", cantidadCartas);
    }

    @Override
    public int pedirJugadaDestino(List<Jugada> jugadasEnMesa) {
        List<String> opciones = new ArrayList<>();
        for (int i = 0; i < jugadasEnMesa.size(); i++) {
            opciones.add((i + 1) + ". " + FormatoVista.jugada(jugadasEnMesa.get(i)));
        }
        return ejecutarEnFxYEsperarInt(() -> {
            ChoiceDialog<String> dialog = new ChoiceDialog<>(opciones.get(0), opciones);
            dialog.setTitle("Enganchar carta");
            dialog.setHeaderText("Seleccioná la jugada donde querés enganchar tu carta:");
            return dialog.showAndWait().map(opciones::indexOf).orElse(CANCELADO);
        });
    }

    /** Devuelve null si el usuario cancela. */
    private String pedirTexto(String titulo, String encabezado) {
        return ejecutarEnFxYEsperarStr(() -> {
            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle(titulo);
            dialog.setHeaderText(encabezado);
            return dialog.showAndWait().orElse(null);
        });
    }

    /** Pide el número de una carta; repite hasta que sea válido o se cancele. */
    private int pedirPosicion(String titulo, String consigna, int cantidad) {
        String error = "";
        while (true) {
            String entrada = pedirTexto(titulo, error + consigna + " (1 a " + cantidad + "):");
            if (entrada == null || entrada.isBlank()) {
                return CANCELADO;
            }
            int numero = aNumero(entrada, cantidad);
            if (numero != CANCELADO) {
                return numero - 1;
            }
            error = "Número inválido.\n";
        }
    }

    private int aNumero(String texto, int maximo) {
        try {
            int numero = Integer.parseInt(texto.trim());
            return (numero >= 1 && numero <= maximo) ? numero : CANCELADO;
        } catch (NumberFormatException e) {
            return CANCELADO;
        }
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
}
