package cl.duoc.pedidos360.analitica.evento;

/** Evento con datos obligatorios faltantes: va directo a la DLT, sin reintentos. */
public class EventoInvalidoException extends RuntimeException {

    public EventoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
