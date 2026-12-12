package ar.unlu.rummyfinal.exceptions;

/** No hay una carta en la posición elegida de la mano. */
public class CartaInexistenteException extends ReglaException {
    public CartaInexistenteException(String mensaje) {
        super(mensaje);
    }
}
