package ar.unlu.rummyfinal.modelo;

import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class Escalera extends Jugada implements Serializable {
    // Permite leer partidas guardadas aunque la clase se recompile
    private static final long serialVersionUID = 1L;

    @Override
    public boolean esValida() {
        if (this.cartas.size() < 3) return false;

        List<Carta> normales = normalesEnOrden();
        int comodines = this.cartas.size() - normales.size();

        for (int i = 1; i < normales.size(); i++) {
            if (normales.get(i).getPalo() != normales.getFirst().getPalo()) {
                return false;
            }
            // Cartas que faltan entre esta y la anterior: las tienen que cubrir los comodines
            int huecos = valor(normales, i) - valor(normales, i - 1) - 1;
            if (huecos < 0) {
                return false; // carta repetida
            }
            comodines -= huecos;
        }
        return comodines >= 0;
    }

    /** Las cartas que no son comodín, de menor a mayor, con el As al final si va después de la K. */
    private List<Carta> normalesEnOrden() {
        List<Carta> normales = new ArrayList<>(this.cartas.stream().filter(c -> !c.esComodin()).toList());
        normales.sort(Comparator.comparingInt(Carta::getNum)); // As=1, K=13
        if (!normales.isEmpty() && normales.getFirst().getNum() == 1) {
            // Va después de la K si como 1 no llega a la carta más alta ni usando los comodines
            int huecosConAsBajo = normales.getLast().getNum() - normales.size();
            if (huecosConAsBajo > this.cartas.size() - normales.size()) {
                normales.add(normales.removeFirst());
            }
        }
        return normales;
    }

    /** Lugar que ocupa la carta en la escalera: el As que quedó al final vale 14. */
    private static int valor(List<Carta> normales, int posicion) {
        int numero = normales.get(posicion).getNum();
        return (numero == 1 && posicion > 0) ? 14 : numero;
    }

    /** Deja las cartas en el orden de la escalera, con cada comodín en el lugar que reemplaza. */
    @Override
    protected void ordenar() {
        List<Carta> normales = normalesEnOrden();
        Deque<Carta> comodines = new ArrayDeque<>(this.cartas.stream().filter(Carta::esComodin).toList());

        List<Carta> ordenadas = new ArrayList<>();
        int anterior = 0; // lugar de la última carta puesta
        for (int i = 0; i < normales.size(); i++) {
            for (int hueco = anterior + 1; i > 0 && hueco < valor(normales, i) && !comodines.isEmpty(); hueco++) {
                ordenadas.add(comodines.pop());
            }
            ordenadas.add(normales.get(i));
            anterior = valor(normales, i);
        }

        // Los comodines que sobran van al final; si ahí no hay más cartas, al principio
        int maximo = (!normales.isEmpty() && normales.getFirst().getNum() == 1) ? 13 : 14;
        while (!comodines.isEmpty()) {
            if (anterior < maximo) {
                ordenadas.add(comodines.pop());
                anterior++;
            } else {
                ordenadas.addFirst(comodines.pop());
            }
        }
        this.cartas = new CopyOnWriteArrayList<>(ordenadas);
    }
}
