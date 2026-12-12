package ar.unlu.rummyfinal.excepciones;

/** Madre de todas las excepciones del juego: una acción no respeta las reglas. */
public class ReglaException extends Exception {
    public ReglaException(String mensaje) {
        super(mensaje);
    }
}
