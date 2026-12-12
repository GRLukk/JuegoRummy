package ar.unlu.rummyfinal.excepciones;

/** No se puede entrar a la sala, marcarse listo o retomar la partida guardada. */
public class SalaException extends ReglaException {
    public SalaException(String mensaje) {
        super(mensaje);
    }
}
