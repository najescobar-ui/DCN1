package cl.duoc.pedidos360.mensajeria.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Binding exchange → cola; se usa al crear y al eliminar.
 *
 * @param routingKey clave o patrón; vacío vale para fanout
 */
public record BindingRequest(
        @NotBlank(message = "es obligatorio") @Pattern(regexp = Nombres.PATRON_NOMBRE, message = Nombres.MENSAJE_NOMBRE) String exchange,
        @NotBlank(message = "es obligatorio") @Pattern(regexp = Nombres.PATRON_NOMBRE, message = Nombres.MENSAJE_NOMBRE) String cola,
        @NotNull(message = "es obligatorio (puede ser vacío)") @Pattern(regexp = Nombres.PATRON_ROUTING_KEY, message = Nombres.MENSAJE_ROUTING_KEY) String routingKey) {
}
