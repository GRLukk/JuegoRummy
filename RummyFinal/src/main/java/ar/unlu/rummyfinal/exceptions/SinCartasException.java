package ar.unlu.rummyfinal.exceptions;

/** No hay cartas para robar en el mazo o en el pozo. */
public class SinCartasException extends ReglaException {
    public SinCartasException(String mensaje) {
        super(mensaje);
    }
}
