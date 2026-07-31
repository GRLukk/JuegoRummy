package ar.unlu.rummyfinal.model;

import ar.edu.unlu.rmimvc.observer.IObservableRemoto;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;

public interface IRummy extends IObservableRemoto {
    void configurarPartida(Modalidad modo, int limitePuntos) throws RemoteException;

    void iniciarRonda() throws RemoteException;

    void procesarCorte(Jugador cortador) throws RemoteException;

    void verificarLimiteDePuntos() throws RemoteException;

    //----- LOGICA DE TURNO -----
    void siguienteTurno() throws RemoteException;

    void avanzarTurno() throws RemoteException;

    void reciclarPilaDescarte() throws RemoteException;

    //----- LOGICA DE ROBAR DEL POZO/MAZO -----
    Carta robarDelMazo() throws RemoteException;

    Carta robarDelPozo() throws RemoteException;

    //----- LOGICA DE BAJAR, DESCARTAR Y ENGANCHAR -----
    boolean bajarJugada(ArrayList<Integer> indices) throws RemoteException;

    boolean descartar(int indice) throws RemoteException;

    boolean engancharCarta(int indiceJugadaGlobal, int indiceCartaMano) throws RemoteException;

    //SETTERS Y GETTERS
    void setGanador(Jugador ganador) throws RemoteException;

    Jugador getJugadorEnTurno() throws RemoteException;

    List<Jugada> getAllJugadasEnMesa() throws RemoteException;

    Jugador getJugadorConMenosPuntos() throws RemoteException;

    Carta getTopePozo() throws RemoteException;

    Jugador getJugadorActual() throws RemoteException;

    List<Jugador> getJugadores() throws RemoteException;

    int getCantidadCartasMazo() throws RemoteException;

    boolean isJuegoTerminado() throws RemoteException;
}
