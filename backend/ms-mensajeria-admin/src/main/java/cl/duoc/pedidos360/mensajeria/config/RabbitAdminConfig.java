package cl.duoc.pedidos360.mensajeria.config;

import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.boot.amqp.autoconfigure.RabbitProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** RabbitAdmin (AMQP) para escribir y cliente HTTP de management para leer. */
@Configuration
@EnableConfigurationProperties(AdminProperties.class)
public class RabbitAdminConfig {

    @Bean
    RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        RabbitAdmin admin = new RabbitAdmin(connectionFactory);
        // Propaga al llamador las declaraciones que fallan.
        admin.setIgnoreDeclarationExceptions(false);
        return admin;
    }

    @Bean
    RestClient managementClient(AdminProperties props, RabbitProperties rabbit) {
        return RestClient.builder()
                .baseUrl(props.managementUrl())
                .defaultHeaders(h -> h.setBasicAuth(rabbit.getUsername(), rabbit.getPassword()))
                .build();
    }
}
