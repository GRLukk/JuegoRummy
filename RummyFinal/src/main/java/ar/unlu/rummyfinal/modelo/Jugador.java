package ar.unlu.rummyfinal.modelo;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class Jugador implements Serializable {
    private static final long serialVersionUID = 1L;
    private String nombre;
    // CopyOnWriteArrayList: RMI puede copiar la lista mientras el juego la modifica
    private final List<Carta> mano;
    private final List<Jugada> jugadasBajadas;
    private int puntajeAcumulado; //para las cartas no ligadas
    private boolean bajoEnTurnosAnteriores;
    private boolean listo;
    private boolean lider; // el líder de la sala elige el modo de juego

    public Jugador(String nombre) {
        this.nombre = nombre;
        this.mano = new CopyOnWriteArrayList<>();
        this.jugadasBajadas = new CopyOnWriteArrayList<>();
        this.listo = false;
    }

    //METODOS DE CARTAS SOBRE EL JUGADOR

    public void sumarPuntos(int puntos) {
        this.puntajeAcumulado += puntos;
    }

    public int calcularPuntosEnMano() {
        int suma = 0;
        for (Carta c : this.mano) {
            suma += c.getPuntos();
        }
        return suma;
    }

    public void resetearMano() {
        this.mano.clear();
        this.jugadasBajadas.clear();
        this.bajoEnTurnosAnteriores = false;
    }

    public Carta descartarCarta(int indice) {
        if (indice >= 0 && indice < this.mano.size()) {
            return this.mano.remove(indice);
        } else {
            return null;
        }
    }

    public void addCarta(Carta newCarta){
        this.mano.add(newCarta);
    }

    public void addJugadaBajada(Jugada jugada) {
        this.jugadasBajadas.add(jugada);
    }

    public void removerCartasDeMano(List<Carta> cartas) {
        this.mano.removeAll(cartas);
    }

    //METODOS POR SOBRE EL JUGADOR
    public boolean haBajadoEnTurnosAnteriores() {
        return bajoEnTurnosAnteriores;
    }

    public void marcarQueYaBajoCartas() {
        this.bajoEnTurnosAnteriores = true;
    }

    public boolean sinCartas() {
        return mano.isEmpty();
    }

    public boolean isListo() {
        return listo;
    }

    public void marcarListo() {
        this.listo = true;
    }

    public boolean isLider() {
        return lider;
    }

    public void setLider(boolean lider) {
        this.lider = lider;
    }

    //GETTERS Y SETTERS
    public int getCantidadCartas() {
        return this.mano.size();
    }

    public int getPuntajeAcumulado() {
        return puntajeAcumulado;
    }

    public List<Carta> getMano() {
        return this.mano;
    }

    public String getNombre() {
        return nombre;
    }

    public List<Jugada> getJugadasBajadas() {
        return this.jugadasBajadas;
    }

    public Carta getCartaEnMano(int indice) {
        // Validamos que el índice esté dentro del rango real de la lista (0 a size-1)
        if (indice >= 0 && indice < this.mano.size()) {
            return this.mano.get(indice);
        }
        // Si el índice no es válido, retornamos null para que quien llame sepa que hubo error
        return null;
    }
}
