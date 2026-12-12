package ar.unlu.rummyfinal.modelo;

import java.io.Serializable;

/** Una fila del ranking: un jugador y las partidas que ganó. */
public class PuntajeRanking implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String nombre;
    private int victorias;

    PuntajeRanking(String nombre) {
        this.nombre = nombre;
    }

    void sumarVictoria() {
        this.victorias++;
    }

    public String getNombre() {
        return nombre;
    }

    public int getVictorias() {
        return victorias;
    }
}
