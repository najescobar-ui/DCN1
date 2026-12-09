package cl.duoc.pedidos360.streaming.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Eventos de prueba para la demo en pedidos.actividad.
 *
 * @param escenario VALIDO, INVALIDO, INCOMPLETO, FALLO_TRANSITORIO o LOTE
 * @param cantidad  pedidos del lote (solo LOTE)
 */
public record PublicarEventosRequest(
        @NotNull(message = "es obligatorio (VALIDO, INVALIDO, INCOMPLETO, FALLO_TRANSITORIO o LOTE)") Escenario escenario,
        @Min(value = 1, message = "debe ser al menos 1") @Max(value = 500, message = "no puede superar 500") Integer cantidad) {

    public enum Escenario {
        VALIDO, INVALIDO, INCOMPLETO, FALLO_TRANSITORIO, LOTE
    }
}
