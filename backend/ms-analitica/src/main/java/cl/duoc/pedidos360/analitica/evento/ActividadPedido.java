package cl.duoc.pedidos360.analitica.evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Evento de pedidos.actividad (key = pedidoId) con la foto completa del pedido tras cada hecho.
 * eventoId evita duplicados; ocurridoEn define la ventana de las métricas.
 */
public record ActividadPedido(
        UUID eventoId,
        int version,
        TipoActividad tipo,
        Long pedidoId,
        String clienteId,
        String clienteUsername,
        String estado,
        String estadoPago,
        String metodoPago,
        BigDecimal total,
        List<Item> items,
        Instant ocurridoEn,
        String origen) {

    /** Línea del pedido. */
    public record Item(Long productoId, String nombre, int cantidad, BigDecimal precioUnitario) {
    }
}
