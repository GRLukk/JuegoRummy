package ar.unlu.rummyfinal.excepciones;

/** La carta no se pudo agregar a una jugada de la mesa. */
public class EngancheInvalidoException extends ReglaException {
    public EngancheInvalidoException(String mensaje) {
        super(mensaje);
    }
}
