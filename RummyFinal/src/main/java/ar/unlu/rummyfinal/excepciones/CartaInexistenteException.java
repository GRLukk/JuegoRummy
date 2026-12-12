package ar.unlu.rummyfinal.excepciones;

/** No hay una carta en la posición elegida de la mano. */
public class CartaInexistenteException extends ReglaException {
    public CartaInexistenteException(String mensaje) {
        super(mensaje);
    }
}
