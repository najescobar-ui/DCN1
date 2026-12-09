package cl.duoc.pedidos360.analitica.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import cl.duoc.pedidos360.analitica.evento.EventoInvalidoException;

/**
 * Manejo de errores común: reintenta los transitorios y manda a la DLT los inválidos o agotados.
 * Luego confirma el offset, así un evento malo no bloquea la partición.
 */
@Configuration
public class KafkaErroresConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErroresConfig.class);

    @Bean
    CommonErrorHandler errorHandler(ProducerFactory<Object, Object> producerFactory, StreamingProperties props) {
        DefaultErrorHandler handler = new DefaultErrorHandler(recuperador(producerFactory, props),
                new FixedBackOff(props.reintentos().espera().toMillis(), props.reintentos().intentos() - 1L));
        handler.addNotRetryableExceptions(EventoInvalidoException.class);
        handler.setRetryListeners((registro, ex, intento) -> log.warn("Intento {}/{} falló en {}-{}@{}: {}", intento,
                props.reintentos().intentos(), registro.topic(), registro.partition(), registro.offset(),
                causa(ex).getMessage()));
        return handler;
    }

    /** Publica en la DLT; los eventos ilegibles se reenvían como bytes y el resto como JSON. */
    private static DeadLetterPublishingRecoverer recuperador(ProducerFactory<Object, Object> producerFactory,
            StreamingProperties props) {
        KafkaTemplate<String, byte[]> bytes = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(
                producerFactory.getConfigurationProperties(), new StringSerializer(), new ByteArraySerializer()));
        Map<Class<?>, KafkaOperations<?, ?>> plantillas = new LinkedHashMap<>();
        plantillas.put(byte[].class, bytes);
        plantillas.put(Object.class, new KafkaTemplate<>(producerFactory));
        String dlt = props.topicos().errores().nombre();
        return new DeadLetterPublishingRecoverer(plantillas, (registro, ex) -> {
            log.error("A {} {}-{}@{} key={}: {}", dlt, registro.topic(), registro.partition(), registro.offset(),
                    registro.key(), causa(ex).getMessage());
            return new TopicPartition(dlt, registro.partition());
        });
    }

    private static Throwable causa(Throwable ex) {
        Throwable c = ex;
        while (c.getCause() != null && c.getCause() != c) {
            c = c.getCause();
        }
        return c;
    }
}
