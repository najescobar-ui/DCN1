package cl.duoc.pedidos360.pedidos.mensajeria;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Nombres de exchanges y routing keys, leídos del bloque "mensajeria" de application.yml. */
@ConfigurationProperties("mensajeria")
public record MensajeriaProperties(Exchanges exchanges, RoutingKeys routingKeys) {

    /**
     * @param eventos  exchange topic de hechos de negocio
     * @param comandos exchange direct de trabajos para un único consumidor
     */
    public record Exchanges(String eventos, String comandos) {
    }

    /**
     * @param pedidoCreado       evento de pedido nuevo
     * @param pedidoEstado       prefijo del cambio de estado (pedido.estado.confirmado)
     * @param pagoAprobado       evento de pago aprobado
     * @param pagoRechazado      evento de pago rechazado o anulado
     * @param generarComprobante comando para emitir el comprobante
     */
    public record RoutingKeys(String pedidoCreado, String pedidoEstado, String pagoAprobado, String pagoRechazado,
            String generarComprobante) {
    }
}
