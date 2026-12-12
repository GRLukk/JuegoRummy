package ar.unlu.rummyfinal.exceptions;

/** No se puede entrar a la sala, marcarse listo o retomar la partida guardada. */
public class SalaException extends ReglaException {
    public SalaException(String mensaje) {
        super(mensaje);
    }
}
