package cl.duoc.pedidos360.notificaciones.evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Evento que publica ms-pedidos. Los estados van como texto para tolerar estados nuevos. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EventoPedido(
        UUID eventoId,
        TipoEvento tipo,
        Long pedidoId,
        String clienteId,
        String clienteUsername,
        String estado,
        String estadoPago,
        String metodoPago,
        BigDecimal total,
        Instant ocurridoEn) {

    /** Número de pedido tal como lo ve el cliente en el sitio. */
    public String numeroPedido() {
        return "#P360-%05d".formatted(pedidoId);
    }
}
