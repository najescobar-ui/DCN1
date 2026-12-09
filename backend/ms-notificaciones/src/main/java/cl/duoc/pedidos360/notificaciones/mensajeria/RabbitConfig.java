package cl.duoc.pedidos360.notificaciones.mensajeria;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.amqp.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topología RabbitMQ: exchanges, colas quorum, bindings y una DLQ por cola.
 * RabbitAdmin la declara al conectarse.
 */
@Configuration
@EnableConfigurationProperties(MensajeriaProperties.class)
public class RabbitConfig {

    private final MensajeriaProperties props;

    public RabbitConfig(MensajeriaProperties props) {
        this.props = props;
    }

    // ---------- Exchanges ----------

    /** Hechos de negocio publicados por ms-pedidos (pedido.creado, pedido.estado.*, pago.*). */
    @Bean
    TopicExchange eventosExchange() {
        return ExchangeBuilder.topicExchange(props.exchanges().eventos()).durable(true).build();
    }

    /** Trabajos dirigidos a un solo consumidor (comprobante.generar). */
    @Bean
    DirectExchange comandosExchange() {
        return ExchangeBuilder.directExchange(props.exchanges().comandos()).durable(true).build();
    }

    /** Dead letter exchange compartido: enruta cada mensaje rechazado a la DLQ de su cola de origen. */
    @Bean
    DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(props.exchanges().dlx()).durable(true).build();
    }

    // ---------- Caso de uso 1: notificar al cliente cada cambio de su pedido o pago ----------

    @Bean
    Queue colaNotificaciones() {
        return colaConDlq(props.colas().notificaciones());
    }

    @Bean
    Queue dlqNotificaciones() {
        return dlq(props.colas().notificaciones());
    }

    /** Una cola puede tener varios bindings: aquí uno por cada patrón (pedido.# y pago.#). */
    @Bean
    Declarables bindingsNotificaciones(Queue colaNotificaciones, TopicExchange eventosExchange) {
        return new Declarables(props.colas().notificaciones().routingKeys().stream()
                .map(patron -> BindingBuilder.bind(colaNotificaciones).to(eventosExchange).with(patron))
                .toList());
    }

    @Bean
    Binding bindingDlqNotificaciones(Queue dlqNotificaciones, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(dlqNotificaciones).to(deadLetterExchange).with(dlqNotificaciones.getName());
    }

    // ---------- Caso de uso 2: emitir el comprobante de un pedido pagado ----------

    @Bean
    Queue colaComprobantes() {
        return colaConDlq(props.colas().comprobantes());
    }

    @Bean
    Queue dlqComprobantes() {
        return dlq(props.colas().comprobantes());
    }

    @Bean
    Binding bindingComprobantes(Queue colaComprobantes, DirectExchange comandosExchange) {
        return BindingBuilder.bind(colaComprobantes).to(comandosExchange)
                .with(props.colas().comprobantes().routingKeys().get(0));
    }

    @Bean
    Binding bindingDlqComprobantes(Queue dlqComprobantes, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(dlqComprobantes).to(deadLetterExchange).with(dlqComprobantes.getName());
    }

    // ---------- Caso de uso 3: bitácora de auditoría de todos los eventos ----------

    @Bean
    Queue colaAuditoria() {
        return colaConDlq(props.colas().auditoria());
    }

    @Bean
    Queue dlqAuditoria() {
        return dlq(props.colas().auditoria());
    }

    @Bean
    Binding bindingAuditoria(Queue colaAuditoria, TopicExchange eventosExchange) {
        return BindingBuilder.bind(colaAuditoria).to(eventosExchange).with(props.colas().auditoria().routingKeys().get(0));
    }

    @Bean
    Binding bindingDlqAuditoria(Queue dlqAuditoria, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(dlqAuditoria).to(deadLetterExchange).with(dlqAuditoria.getName());
    }

    // ---------- Consumidores ----------

    /** Listeners con ACK manual y prefetch limitado; sin reencolar por defecto para evitar bucles. */
    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setPrefetchCount(props.prefetch());
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    /** Cola quorum con DLX; el delivery-limit respalda los reintentos del consumidor. */
    private Queue colaConDlq(MensajeriaProperties.Cola cola) {
        return QueueBuilder.durable(cola.nombre())
                .quorum()
                .deadLetterExchange(props.exchanges().dlx())
                .deadLetterRoutingKey(props.dlqDe(cola))
                .deliveryLimit(props.maxIntentos() + 2)
                .ttl(props.retencion().principal().ttlMs())
                .maxLength(props.retencion().principal().maxMensajes())
                .overflow(QueueBuilder.Overflow.dropHead)
                .build();
    }

    /** DLQ quorum sin DLX; TTL y largo máximo la limpian y el delivery-limit evita bucles. */
    private Queue dlq(MensajeriaProperties.Cola cola) {
        return QueueBuilder.durable(props.dlqDe(cola))
                .quorum()
                .deliveryLimit(props.maxIntentos() + 2)
                .ttl(props.retencion().dlq().ttlMs())
                .maxLength(props.retencion().dlq().maxMensajes())
                .overflow(QueueBuilder.Overflow.dropHead)
                .build();
    }
}
