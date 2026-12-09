package cl.duoc.pedidos360.pedidos.model;

import java.util.Set;

public enum EstadoPedido {
    PENDIENTE, CONFIRMADO, DESPACHADO, ENTREGADO, CANCELADO;

    /** Solo avanza en orden y se cancela antes del reparto; ENTREGADO y CANCELADO son finales. */
    public Set<EstadoPedido> siguientes() {
        return switch (this) {
            case PENDIENTE -> Set.of(CONFIRMADO, CANCELADO);
            case CONFIRMADO -> Set.of(DESPACHADO, CANCELADO);
            case DESPACHADO -> Set.of(ENTREGADO);
            case ENTREGADO, CANCELADO -> Set.of();
        };
    }

    public boolean puedePasarA(EstadoPedido nuevo) {
        return siguientes().contains(nuevo);
    }
}
