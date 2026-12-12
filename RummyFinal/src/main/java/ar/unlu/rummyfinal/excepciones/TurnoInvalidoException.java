package ar.unlu.rummyfinal.excepciones;

/** La acción no corresponde ahora: no es tu turno o todavía no toca ese paso. */
public class TurnoInvalidoException extends ReglaException {
    public TurnoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
