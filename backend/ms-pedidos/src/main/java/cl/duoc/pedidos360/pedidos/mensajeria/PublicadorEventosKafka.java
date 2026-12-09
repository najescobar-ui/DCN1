package cl.duoc.pedidos360.pedidos.mensajeria;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import cl.duoc.pedidos360.pedidos.evento.ActividadPedido;

/**
 * Publica cada evento en Kafka con key = pedidoId, en JSON y acks=all.
 * Corre tras el commit y es asíncrono: si Kafka cae, solo queda en el log.
 */
@Component
@EnableConfigurationProperties(StreamingProperties.class)
@ConditionalOnProperty(name = "streaming.habilitado", havingValue = "true", matchIfMissing = true)
public class PublicadorEventosKafka {

    private static final Logger log = LoggerFactory.getLogger(PublicadorEventosKafka.class);

    private final KafkaTemplate<String, ActividadPedido> template;
    private final StreamingProperties props;

    public PublicadorEventosKafka(KafkaTemplate<String, ActividadPedido> template, StreamingProperties props) {
        this.template = template;
        this.props = props;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publicar(ActividadPedido evento) {
        String key = evento.pedidoId().toString();
        try {
            template.send(props.topico(), key, evento).whenComplete((resultado, ex) -> {
                if (ex != null) {
                    log.error("No se pudo publicar {} del pedido {} en {}: {}", evento.tipo(), evento.pedidoId(),
                            props.topico(), ex.getMessage());
                } else {
                    log.info("Publicado {} pedido={} -> {}-{}@{}", evento.tipo(), evento.pedidoId(), props.topico(),
                            resultado.getRecordMetadata().partition(), resultado.getRecordMetadata().offset());
                }
            });
        } catch (KafkaException ex) {
            // Con los brokers caídos falla antes de encolarse, tras max.block.ms.
            log.error("Kafka no disponible para {} del pedido {}: {}", evento.tipo(), evento.pedidoId(), ex.getMessage());
        }
    }
}
