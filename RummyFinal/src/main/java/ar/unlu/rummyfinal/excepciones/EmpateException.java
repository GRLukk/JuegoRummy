package ar.unlu.rummyfinal.excepciones;

/** No se puede proponer o responder un empate. */
public class EmpateException extends ReglaException {
    public EmpateException(String mensaje) {
        super(mensaje);
    }
}
