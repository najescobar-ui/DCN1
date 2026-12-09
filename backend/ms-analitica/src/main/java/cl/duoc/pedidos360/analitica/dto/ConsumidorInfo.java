package cl.duoc.pedidos360.analitica.dto;

import java.util.List;
import java.util.Map;

/**
 * Estado de los consumidores de un grupo en esta instancia.
 * @param asignaciones particiones asignadas a cada client id
 */
public record ConsumidorInfo(String id, String grupo, List<String> topicos, boolean activo, int consumidores,
        int maximo, Map<String, List<String>> asignaciones) {
}
