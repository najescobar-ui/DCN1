package cl.duoc.pedidos360.pedidos.evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import cl.duoc.pedidos360.pedidos.model.Pedido;

/**
 * Evento de streaming (pedidos.actividad, key = pedidoId) con la foto completa del pedido.
 *
 * @param eventoId   id único para descartar duplicados
 * @param version    versión del esquema
 * @param tipo       qué pasó
 * @param pedidoId   key del mensaje: mismo pedido, misma partición
 * @param clienteId  sub de Cognito del dueño
 * @param items      líneas del pedido
 * @param ocurridoEn cuándo pasó
 * @param origen     microservicio que lo publica
 */
public record ActividadPedido(
        UUID eventoId,
        int version,
        TipoEvento tipo,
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

    public static final int VERSION = 1;

    public record Item(Long productoId, String nombre, int cantidad, BigDecimal precioUnitario) {
    }

    public static ActividadPedido de(TipoEvento tipo, Pedido pedido) {
        List<Item> items = pedido.getItems().stream()
                .map(i -> new Item(i.getProductoId(), i.getNombreProducto(), i.getCantidad(), i.getPrecioUnitario()))
                .toList();
        return new ActividadPedido(UUID.randomUUID(), VERSION, tipo, pedido.getId(), pedido.getClienteId(),
                pedido.getClienteUsername(), pedido.getEstado().name(), pedido.getEstadoPago().name(),
                pedido.getMetodoPago() == null ? null : pedido.getMetodoPago().name(), pedido.getTotal(), items,
                Instant.now(), "ms-pedidos");
    }
}
