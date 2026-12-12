package ar.unlu.rummyfinal.modelo;

import java.io.Serializable;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public abstract class Jugada implements Serializable {
    private static final long serialVersionUID = 1L;
    protected List<Carta> cartas;

    public Jugada() {
        this.cartas = new CopyOnWriteArrayList<>();
    }

    protected void ordenar() {
        this.cartas.sort(Comparator.comparingInt(Carta::getNum));
    }

    public abstract boolean esValida();

    public boolean intentarEnganchar(Carta carta) {
        this.cartas.add(carta);

        if (this.esValida()) {
            ordenar();
            return true;
        }
        this.cartas.remove(carta);
        return false;
    }

    //GETTERS Y SETTERS
    public void agregarCarta(Carta carta) {
        this.cartas.add(carta);
        ordenar();
    }

    public void setCartas(List<Carta> cartas) {
        this.cartas = new CopyOnWriteArrayList<>(cartas);
        ordenar();
    }

    public List<Carta> getCartas() {
        return this.cartas;
    }
}
