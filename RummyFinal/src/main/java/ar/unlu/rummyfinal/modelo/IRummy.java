package ar.unlu.rummyfinal.modelo;

import ar.edu.unlu.rmimvc.observer.IObservableRemoto;
import ar.unlu.rummyfinal.excepciones.*;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;

/**
 * Lo único que un cliente puede pedirle al modelo: acciones de un jugador y consultas.
 * El manejo de rondas, turnos y puntajes es interno de Rummy.
 */
public interface IRummy extends IObservableRemoto {
    //----- LOBBY -----
    int agregarJugador(String nombreJugador) throws RemoteException, SalaException;

    void configurarModoLobby(Modalidad modo, int limitePuntos) throws RemoteException;

    void marcarListo(int indiceJugador) throws RemoteException, SalaException;

    //----- PARTIDA GUARDADA -----
    /** Jugadores de la partida guardada; vacía si no hay ninguna. */
    List<String> getNombresPartidaGuardada() throws RemoteException;

    void retomarPartidaGuardada() throws RemoteException, SalaException;

    /** Jugadores que se esperan en la sala; vacía si la partida es nueva. */
    List<String> getNombresEsperados() throws RemoteException;

    int getIndiceJugador(String nombre) throws RemoteException;

    //----- CONEXIONES -----
    /** El jugador cierra su juego: en la sala libera el lugar; en plena partida la suspende. */
    void abandonar(String nombre) throws RemoteException;

    String getMotivoSuspension() throws RemoteException;

    //----- EMPATE -----
    /** Cualquier jugador puede proponerlo en medio de la partida. */
    void proponerEmpate(int indiceJugador) throws RemoteException, EmpateException;

    /** Si alguien rechaza, la propuesta se cae; si aceptan todos, la partida termina empatada. */
    void responderEmpate(int indiceJugador, boolean acepta) throws RemoteException, EmpateException;

    String getNombreProponenteEmpate() throws RemoteException;

    String getNombreRechazoEmpate() throws RemoteException;

    //----- ACCIONES DEL TURNO -----
    Carta robarDelMazo(int indiceJugador) throws RemoteException, TurnoInvalidoException, SinCartasException;

    Carta robarDelPozo(int indiceJugador) throws RemoteException, TurnoInvalidoException, SinCartasException;

    void bajarJugada(int indiceJugador, ArrayList<Integer> indices) throws RemoteException, TurnoInvalidoException, CartaInexistenteException, JugadaInvalidaException;

    void engancharCarta(int indiceJugador, int indiceJugadaGlobal, int indiceCartaMano)
            throws RemoteException, TurnoInvalidoException, CartaInexistenteException, EngancheInvalidoException;

    void descartar(int indiceJugador, int indiceCarta) throws RemoteException, TurnoInvalidoException, CartaInexistenteException;

    //----- CONSULTAS -----
    List<PuntajeRanking> getRanking() throws RemoteException;

    List<Jugada> getAllJugadasEnMesa() throws RemoteException;

    Carta getTopePozo() throws RemoteException;

    Jugador getJugadorActual() throws RemoteException;

    List<Jugador> getJugadores() throws RemoteException;

    Jugador getGanador() throws RemoteException;

    int getCantidadCartasMazo() throws RemoteException;

    int getIndiceJugadorActual() throws RemoteException;

    int getNumeroTurno() throws RemoteException;

    FaseTurno getFaseTurno() throws RemoteException;

    boolean isJuegoIniciado() throws RemoteException;

    boolean isJuegoTerminado() throws RemoteException;
}
