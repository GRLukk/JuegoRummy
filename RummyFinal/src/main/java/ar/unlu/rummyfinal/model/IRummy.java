package ar.unlu.rummyfinal.model;

import ar.edu.unlu.rmimvc.observer.IObservableRemoto;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;

/**
 * Lo único que un cliente puede pedirle al modelo: acciones de un jugador y consultas.
 * El manejo de rondas, turnos y puntajes es interno de Rummy.
 */
public interface IRummy extends IObservableRemoto {
    //----- LOBBY -----
    int agregarJugador(String nombreJugador) throws RemoteException, ReglaException;

    void configurarModoLobby(Modalidad modo, int limitePuntos) throws RemoteException;

    void marcarListo(int indiceJugador) throws RemoteException, ReglaException;

    //----- PARTIDA GUARDADA -----
    /** Jugadores de la partida guardada; vacía si no hay ninguna. */
    List<String> getNombresPartidaGuardada() throws RemoteException;

    void retomarPartidaGuardada() throws RemoteException, ReglaException;

    /** Jugadores que se esperan en la sala; vacía si la partida es nueva. */
    List<String> getNombresEsperados() throws RemoteException;

    int getIndiceJugador(String nombre) throws RemoteException;

    //----- ACCIONES DEL TURNO -----
    Carta robarDelMazo(int indiceJugador) throws RemoteException, ReglaException;

    Carta robarDelPozo(int indiceJugador) throws RemoteException, ReglaException;

    void bajarJugada(int indiceJugador, ArrayList<Integer> indices) throws RemoteException, ReglaException;

    void engancharCarta(int indiceJugador, int indiceJugadaGlobal, int indiceCartaMano)
            throws RemoteException, ReglaException;

    void descartar(int indiceJugador, int indiceCarta) throws RemoteException, ReglaException;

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
