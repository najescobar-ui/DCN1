package cl.duoc.pedidos360.pedidos.model;

public enum MetodoPago {
    /** Tarjeta vía Webpay Plus. */
    TARJETA,
    /** Transferencia; un admin confirma el comprobante. */
    TRANSFERENCIA,
    /** Efectivo contra entrega. */
    EFECTIVO
}
