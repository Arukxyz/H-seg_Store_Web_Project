package pe.edu.utp.hoseg.web.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Series de los tres gráficos del panel (4.2), ya calculadas en el servidor a partir
 * de los pedidos web del periodo. panel-charts.js solo las dibuja.
 *
 * @param fechas         días con ventas pagadas ("dd/MM", hora de Lima), los 7 más recientes, de antiguo a reciente
 * @param ventas         monto pagado (venta.total, sin envío) de cada día de {@code fechas}
 * @param ticketPromedio monto pagado del periodo entre pedidos pagados; 0 si no hay
 * @param entregados     pedidos con el envío ENTREGADO
 * @param enProceso      pedidos PAGADO cuyo envío aún no se entrega
 */
public record GraficosPanel(
        List<String> fechas,
        List<BigDecimal> ventas,
        BigDecimal ticketPromedio,
        long pagados,
        long pendientes,
        long anulados,
        long delivery,
        long recojo,
        long entregados,
        long enProceso) {
}
