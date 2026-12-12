package ar.unlu.rummyfinal.modelo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Mazo implements Serializable {
    // Permite leer partidas guardadas aunque la clase se recompile
    private static final long serialVersionUID = 1L;

    private ArrayList<Carta> cartas;

    /** Una sola baraja francesa: 4 palos de 13 cartas más 2 comodines = 54 cartas. */
    public Mazo() {
        this.cartas = new ArrayList<>();
        for (Palo palo : Palo.values()) {
            if (palo == Palo.COMODIN) {
                continue;
            }
            for (int valor = 1; valor <= 13; valor++) {
                this.cartas.add(new Carta(palo, valor));
            }
        }
        this.cartas.add(new Carta(Palo.COMODIN, 0));
        this.cartas.add(new Carta(Palo.COMODIN, 0));
    }

    public void barajar() {
        Collections.shuffle(this.cartas);
    }

    public Carta sacarCarta() {
        if (!this.cartas.isEmpty()) {
            return this.cartas.removeFirst();
        }
        return null;
    }

    public void recargar(List<Carta> cartasViejas) {
        this.cartas.addAll(cartasViejas);
    }

    //GETTERS Y SETTERS
    public int getCantidadCartas() {
        return this.cartas.size();
    }

    public boolean estaVacio() {
        return this.cartas.isEmpty();
    }
}
