package cl.duoc.pedidos360.analitica.evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Métrica de una ventana en ventas.metricas (key = ventana, tópico compactado).
 * La ventana es su inicio en UTC, por ejemplo 2026-11-25T15:04Z.
 */
public record MetricaVentas(
        String ventana,
        Instant inicio,
        Instant fin,
        long pedidosCreados,
        long pedidosPagados,
        long pedidosCancelados,
        BigDecimal montoPagado,
        BigDecimal ticketPromedio,
        long unidadesVendidas,
        List<ProductoVendido> topProductos,
        Map<String, Long> porMetodoPago,
        long eventosProcesados,
        Instant generadoEn) {

    public record ProductoVendido(Long productoId, String nombre, long unidades, BigDecimal monto) {
    }
}
