package cl.duoc.pedidos360.analitica.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bloque streaming de application.yml: tópicos, grupos, ventana y reintentos. */
@ConfigurationProperties("streaming")
public record StreamingProperties(Topicos topicos, Grupos grupos, int concurrencia, Duration ventana,
        int ventanasEnTablero, Reintentos reintentos) {

    public record Topicos(Topico actividad, Topico metricas, Topico errores) {
    }

    /** Configuración de un tópico; cleanupPolicy: delete, compact o compact,delete. */
    public record Topico(String nombre, int particiones, short replicas, int minInsync, String cleanupPolicy,
            long retencionMs, long retencionBytes, long segmentoMs) {
    }

    /** Un consumer group por caso de uso. */
    public record Grupos(String analitica, String seguimiento, String tablero) {
    }

    /** intentos incluye el primero; espera es la pausa entre cada uno. */
    public record Reintentos(int intentos, Duration espera) {
    }
}
