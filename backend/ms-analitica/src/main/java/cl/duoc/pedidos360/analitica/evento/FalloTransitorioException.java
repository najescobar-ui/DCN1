package cl.duoc.pedidos360.analitica.evento;

/** Error recuperable: se reintenta antes de mandarlo a la DLT. */
public class FalloTransitorioException extends RuntimeException {

    public FalloTransitorioException(String mensaje) {
        super(mensaje);
    }
}
