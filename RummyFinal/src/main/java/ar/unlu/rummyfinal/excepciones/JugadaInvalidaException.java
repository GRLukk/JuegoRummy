package ar.unlu.rummyfinal.excepciones;

/** Las cartas elegidas no forman una pierna ni una escalera. */
public class JugadaInvalidaException extends ReglaException {
    public JugadaInvalidaException(String mensaje) {
        super(mensaje);
    }
}
