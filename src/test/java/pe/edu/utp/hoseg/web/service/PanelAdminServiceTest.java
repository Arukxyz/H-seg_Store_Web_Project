package pe.edu.utp.hoseg.web.service;

import org.junit.jupiter.api.Test;
import pe.edu.utp.hoseg.web.dto.GraficosPanel;
import pe.edu.utp.hoseg.web.dto.PedidoAdmin;
import pe.edu.utp.hoseg.web.model.EstadoEnvio;
import pe.edu.utp.hoseg.web.model.EstadoVenta;
import pe.edu.utp.hoseg.web.model.TipoEnvio;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PanelAdminServiceTest {

    // graficos() solo trabaja con la lista recibida: no toca repositorios
    private final PanelAdminService servicio = new PanelAdminService(null, null, null, null, null);

    @Test
    void lasSeriesSalenDeLosPedidosDelPeriodo() {
        GraficosPanel g = servicio.graficos(List.of(
                pedido("2026-10-22T10:00:00-05:00", "100.00", EstadoVenta.PAGADO, TipoEnvio.DELIVERY, EstadoEnvio.ENTREGADO),
                pedido("2026-10-22T18:00:00-05:00", "50.00", EstadoVenta.PAGADO, TipoEnvio.RECOJO_TIENDA, EstadoEnvio.PREPARANDO),
                pedido("2026-10-23T09:00:00-05:00", "30.00", EstadoVenta.PAGADO, null, null),
                pedido("2026-10-23T09:30:00-05:00", "80.00", EstadoVenta.PENDIENTE, TipoEnvio.DELIVERY, EstadoEnvio.PENDIENTE),
                pedido("2026-10-23T11:00:00-05:00", "70.00", EstadoVenta.ANULADO, TipoEnvio.DELIVERY, EstadoEnvio.CANCELADO)));

        assertThat(g.pagados()).isEqualTo(3);
        assertThat(g.pendientes()).isEqualTo(1);
        assertThat(g.anulados()).isEqualTo(1);
        assertThat(g.fechas()).containsExactly("22/10", "23/10");
        assertThat(g.ventas()).containsExactly(new BigDecimal("150.00"), new BigDecimal("30.00"));
        assertThat(g.ticketPromedio()).isEqualByComparingTo("60.00");
        assertThat(g.delivery()).isEqualTo(3);
        assertThat(g.recojo()).isEqualTo(1);
        // Entregado solo el primero; los otros dos pagados siguen en proceso (el pendiente no cuenta)
        assertThat(g.entregados()).isEqualTo(1);
        assertThat(g.enProceso()).isEqualTo(2);
    }

    @Test
    void elDiaEsElDeLimaYSoloSalenLosSieteMasRecientes() {
        List<PedidoAdmin> pedidos = new ArrayList<>();
        for (int dia = 1; dia <= 9; dia++) {
            pedidos.add(pedido("2026-10-0" + dia + "T12:00:00-05:00", "10.00", EstadoVenta.PAGADO, null, null));
        }
        // 00:30 UTC del día 10 sigue siendo el 9 en Lima
        pedidos.add(pedido("2026-10-10T00:30:00Z", "5.00", EstadoVenta.PAGADO, null, null));

        GraficosPanel g = servicio.graficos(pedidos);

        assertThat(g.fechas()).hasSize(PanelAdminService.DIAS_GRAFICO)
                .containsExactly("03/10", "04/10", "05/10", "06/10", "07/10", "08/10", "09/10");
        assertThat(g.ventas().get(6)).isEqualByComparingTo("15.00");
    }

    @Test
    void sinPedidosTodoQuedaEnCero() {
        GraficosPanel g = servicio.graficos(List.of());
        assertThat(g.fechas()).isEmpty();
        assertThat(g.ticketPromedio()).isEqualByComparingTo("0");
        assertThat(g.pagados() + g.pendientes() + g.anulados()).isZero();
    }

    private static PedidoAdmin pedido(String fecha, String total, EstadoVenta estado, TipoEnvio tipo, EstadoEnvio envio) {
        return new PedidoAdmin("WEB-000001", "Ana Torres", OffsetDateTime.parse(fecha), new BigDecimal(total),
                BigDecimal.ZERO, estado, tipo, envio);
    }
}
