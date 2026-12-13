package ar.unlu.rummyfinal.vista;

import ar.unlu.rummyfinal.controlador.Controlador;
import ar.unlu.rummyfinal.modelo.Carta;
import ar.unlu.rummyfinal.modelo.Evento;
import ar.unlu.rummyfinal.modelo.Jugada;
import ar.unlu.rummyfinal.modelo.Jugador;
import ar.unlu.rummyfinal.modelo.Modalidad;
import ar.unlu.rummyfinal.modelo.PuntajeRanking;

import java.util.List;

/**
 * Contrato entre el controlador y las vistas.
 * El controlador dice QUÉ mostrar o pedir; cada vista decide CÓMO hacerlo.
 * Las posiciones que devuelven los métodos "pedir" empiezan en 0.
 */
public interface IVista {
    /** Valor devuelto cuando el usuario cancela una elección. */
    int CANCELADO = -1;

    /** Lo que el usuario puede hacer después de robar. */
    enum Accion { BAJAR, DESCARTAR, ENGANCHAR }

    void setControlador(Controlador controlador);

    //----- PEDIDOS AL USUARIO (esperan la respuesta) -----
    String pedirNombre();

    Modalidad pedirModoJuego();

    /** true si el anfitrión quiere retomar la partida guardada. */
    boolean pedirContinuarPartida(List<String> nombresGuardados);

    int pedirPuntajeLimite();

    void esperarListo();

    /** true si elige robar del pozo; false si elige el mazo. */
    boolean pedirRobarDelPozo();

    Accion pedirAccion();

    /** Lista vacía si el usuario cancela. */
    List<Integer> pedirCartasABajar(int cantidadCartas);

    int pedirCartaADescartar(int cantidadCartas);

    int pedirCartaAEnganchar(int cantidadCartas);

    int pedirJugadaDestino(List<Jugada> jugadasEnMesa);

    /** true si el jugador acepta el empate que propuso otro. */
    boolean pedirRespuestaEmpate(String nombreQuienPropone);

    //----- PANTALLAS -----
    /** nombresEsperados viene vacía si la partida es nueva. */
    void mostrarLobby(List<Jugador> jugadores, int miIndice, List<String> nombresEsperados,
                      List<PuntajeRanking> ranking);

    void mostrarMiTurno(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores, int miIndice);

    void mostrarEsperandoTurno(Carta topePozo, int cartasEnMazo, List<Jugador> jugadores,
                               int miIndice, int indiceJugadorActual);

    void mostrarPuntajesParciales(List<Jugador> jugadores);

    void mostrarGanador(String nombre, List<PuntajeRanking> ranking);

    //----- AVISOS -----
    void mostrarEsAnfitrion();

    void mostrarComienzoDeRonda();

    void mostrarCartaRobada(Carta carta);

    void mostrarJugadaBajada();

    void mostrarDescarte();

    void mostrarEnganche();

    void mostrarSinJugadasEnMesa();

    void mostrarAccionCancelada();

    void mostrarJugadaAjena(String nombre, Evento evento);

    void mostrarMazoReciclado();

    void mostrarErrorGuardado();

    /** Muestra el cartel con las reglas y espera a que el jugador lo cierre. */
    void mostrarReglas();

    void mostrarRummy(String nombre);

    //----- EMPATE -----
    /** A quien lo propuso: espera que respondan los demás. */
    void mostrarEsperandoRespuestasEmpate();

    /** Alguien rechazó: se cierra la propuesta y la partida sigue. */
    void mostrarEmpateRechazado(String nombreQuienRechazo);

    /** Todos aceptaron: la partida terminó sin ganador. Corta cualquier pedido que esté esperando. */
    void mostrarEmpate(List<PuntajeRanking> ranking);

    /** Un jugador se fue: la partida queda guardada. Corta cualquier pedido que esté esperando. */
    void mostrarPartidaSuspendida(String motivo);

    void mostrarError(String motivo);

    void mostrarErrorConexion(String detalle);
}
