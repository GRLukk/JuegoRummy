package ar.unlu.rummyfinal.model;

/** Se lanza cuando una acción no respeta las reglas del juego. */
public class ReglaException extends Exception {
    public ReglaException(String mensaje) {
        super(mensaje);
    }
}
