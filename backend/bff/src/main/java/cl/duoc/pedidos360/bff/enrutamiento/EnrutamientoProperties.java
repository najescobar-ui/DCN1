package cl.duoc.pedidos360.bff.enrutamiento;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tabla de enrutamiento del BFF (app.enrutamiento): prefijo de ruta → URL del microservicio.
 */
@ConfigurationProperties("app.enrutamiento")
public record EnrutamientoProperties(Duration timeout, List<Ruta> rutas) {

    public record Ruta(String prefijo, String destino) {
    }

    /** Microservicio que atiende la ruta, o vacío si ningún prefijo coincide. */
    public Optional<Ruta> resolver(String path) {
        return rutas.stream()
                .filter(r -> path.equals(r.prefijo()) || path.startsWith(r.prefijo() + "/"))
                .findFirst();
    }
}
