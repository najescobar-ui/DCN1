package cl.duoc.pedidos360.pedidos.client;

import java.math.BigDecimal;

/** Campos de ms-productos que usa este servicio. */
public record ProductoDto(Long id, String nombre, BigDecimal precio, Integer stock) {
}
