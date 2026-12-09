package cl.duoc.pedidos360.mensajeria.exception;

/** Conflicto con el estado actual (409): ya existe, está protegido o RabbitMQ lo rechazó. */
public class OperacionRechazadaException extends RuntimeException {
    public OperacionRechazadaException(String mensaje) {
        super(mensaje);
    }
}
