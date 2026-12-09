package cl.duoc.pedidos360.analitica.proyeccion;

import java.util.LinkedHashSet;
import java.util.SequencedSet;
import java.util.UUID;

/**
 * Últimos eventoId procesados, para no contar dos veces un evento.
 * Los duplicados aparecen al rehidratar o tras un rebalance (entrega al menos una vez).
 */
final class EventosVistos {

    private final int capacidad;
    private final SequencedSet<UUID> vistos = new LinkedHashSet<>();

    EventosVistos(int capacidad) {
        this.capacidad = capacidad;
    }

    /** @return true si es la primera vez que se ve este evento */
    boolean registrar(UUID eventoId) {
        if (!vistos.add(eventoId)) {
            return false;
        }
        if (vistos.size() > capacidad) {
            vistos.removeFirst();
        }
        return true;
    }

    int cantidad() {
        return vistos.size();
    }
}
