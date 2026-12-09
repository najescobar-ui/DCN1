package cl.duoc.pedidos360.notificaciones.mensajeria;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Nombres de exchanges, colas y bindings del bloque mensajeria de application.yml. */
@ConfigurationProperties("mensajeria")
public record MensajeriaProperties(
        Exchanges exchanges,
        Colas colas,
        String sufijoDlq,
        int maxIntentos,
        int prefetch,
        boolean simularFallos,
        Retencion retencion) {

    /** Exchange topic de eventos, direct de comandos y DLX compartido. */
    public record Exchanges(String eventos, String comandos, String dlx) {
    }

    public record Colas(Cola notificaciones, Cola comprobantes, Cola auditoria) {
    }

    /** Cola y las routing keys (o patrones) de su binding. */
    public record Cola(String nombre, List<String> routingKeys) {
    }

    /** Retención: lo que vence en la cola principal pasa a la DLQ; en la DLQ se elimina. */
    public record Retencion(Limites principal, Limites dlq) {
    }

    /** TTL (x-message-ttl) y largo máximo (x-max-length) de la cola. */
    public record Limites(int ttlMs, int maxMensajes) {
    }

    /** Nombre de la DLQ de una cola; también es la routing key con que el DLX la alcanza. */
    public String dlqDe(Cola cola) {
        return cola.nombre() + sufijoDlq;
    }
}
