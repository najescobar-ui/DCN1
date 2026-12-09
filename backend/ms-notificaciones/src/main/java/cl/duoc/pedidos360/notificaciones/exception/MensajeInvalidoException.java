package cl.duoc.pedidos360.notificaciones.exception;

/** Error no recuperable: mensaje ilegible o incompleto. Va directo a la DLQ. */
public class MensajeInvalidoException extends RuntimeException {

    public MensajeInvalidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public MensajeInvalidoException(String mensaje) {
        super(mensaje);
    }
}
