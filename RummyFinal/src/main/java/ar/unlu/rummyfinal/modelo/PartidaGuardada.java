package ar.unlu.rummyfinal.modelo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** Foto de una partida al comienzo de un turno: todo lo necesario para retomarla. */
class PartidaGuardada implements Serializable {
    private static final long serialVersionUID = 1L;

    final ArrayList<Jugador> jugadores;
    final Mazo mazo;
    final ArrayList<Carta> pilaDescarte;
    final int indiceJugadorActual;
    final int indiceMano;
    final Modalidad modalidad;
    final int puntajeLimite;

    PartidaGuardada(List<Jugador> jugadores, Mazo mazo, List<Carta> pilaDescarte,
                    int indiceJugadorActual, int indiceMano, Modalidad modalidad, int puntajeLimite) {
        this.jugadores = new ArrayList<>(jugadores);
        this.mazo = mazo;
        this.pilaDescarte = new ArrayList<>(pilaDescarte);
        this.indiceJugadorActual = indiceJugadorActual;
        this.indiceMano = indiceMano;
        this.modalidad = modalidad;
        this.puntajeLimite = puntajeLimite;
    }

    List<String> getNombres() {
        return new ArrayList<>(jugadores.stream().map(Jugador::getNombre).toList());
    }
}
