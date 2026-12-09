package cl.duoc.pedidos360.pedidos.evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import cl.duoc.pedidos360.pedidos.model.EstadoPago;
import cl.duoc.pedidos360.pedidos.model.EstadoPedido;
import cl.duoc.pedidos360.pedidos.model.MetodoPago;
import cl.duoc.pedidos360.pedidos.model.Pedido;

/**
 * Foto del pedido que viaja por RabbitMQ; los consumidores no necesitan llamar a ms-pedidos.
 *
 * @param eventoId id único para descartar duplicados
 */
public record EventoPedido(
        UUID eventoId,
        TipoEvento tipo,
        Long pedidoId,
        String clienteId,
        String clienteUsername,
        EstadoPedido estado,
        EstadoPago estadoPago,
        MetodoPago metodoPago,
        BigDecimal total,
        Instant ocurridoEn) {

    public static EventoPedido de(TipoEvento tipo, Pedido pedido) {
        return new EventoPedido(UUID.randomUUID(), tipo, pedido.getId(), pedido.getClienteId(),
                pedido.getClienteUsername(), pedido.getEstado(), pedido.getEstadoPago(), pedido.getMetodoPago(),
                pedido.getTotal(), Instant.now());
    }
}
