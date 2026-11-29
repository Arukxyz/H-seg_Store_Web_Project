package pe.edu.utp.hoseg.web.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.hoseg.web.dto.DatosPanel;
import pe.edu.utp.hoseg.web.dto.GraficosPanel;
import pe.edu.utp.hoseg.web.dto.IndicadoresPanel;
import pe.edu.utp.hoseg.web.dto.PedidoAdmin;
import pe.edu.utp.hoseg.web.model.Envio;
import pe.edu.utp.hoseg.web.model.EstadoEnvio;
import pe.edu.utp.hoseg.web.model.EstadoVenta;
import pe.edu.utp.hoseg.web.model.OrigenVenta;
import pe.edu.utp.hoseg.web.model.TipoEnvio;
import pe.edu.utp.hoseg.web.model.Venta;
import pe.edu.utp.hoseg.web.repository.DonacionRepository;
import pe.edu.utp.hoseg.web.repository.EnvioRepository;
import pe.edu.utp.hoseg.web.repository.VentaRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Panel del administrador web (4.2, CU-21). Solo consulta: confirmar o anular
 * pedidos y mover stock es del escritorio. Las fechas se interpretan en hora
 * de Lima; el periodo es [desde, hasta] por días completos.
 */
@Service
@Transactional(readOnly = true)
public class PanelAdminService {

    public static final ZoneId LIMA = ZoneId.of("America/Lima");

    /** Días con ventas que muestra el gráfico de barras, para que nunca se amontone. */
    public static final int DIAS_GRAFICO = 7;
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private final VentaRepository ventaRepository;
    private final EnvioRepository envioRepository;
    private final DonacionRepository donacionRepository;
    private final ContactoService contactoService;
    private final ReclamacionService reclamacionService;

    public PanelAdminService(VentaRepository ventaRepository,
                             EnvioRepository envioRepository,
                             DonacionRepository donacionRepository,
                             ContactoService contactoService,
                             ReclamacionService reclamacionService) {
        this.ventaRepository = ventaRepository;
        this.envioRepository = envioRepository;
        this.donacionRepository = donacionRepository;
        this.contactoService = contactoService;
        this.reclamacionService = reclamacionService;
    }

    /** Tarjetas del panel para el periodo (desde y hasta incluidos). */
    public IndicadoresPanel indicadores(LocalDate desde, LocalDate hasta) {
        OffsetDateTime inicio = inicioDe(desde);
        OffsetDateTime fin = inicioDe(hasta.plusDays(1));
        BigDecimal vendido = ventaRepository.sumarTotal(OrigenVenta.WEB, EstadoVenta.PAGADO, inicio, fin);
        return new IndicadoresPanel(
                ventaRepository.countByOrigenAndFechaGreaterThanEqual(OrigenVenta.WEB, inicioDe(LocalDate.now(LIMA))),
                ventaRepository.countByOrigenAndEstado(OrigenVenta.WEB, EstadoVenta.PENDIENTE),
                vendido,
                ImpactoService.sumar(donacionRepository.delPeriodo(inicio, fin), u -> true),
                contactoService.nuevos(),
                reclamacionService.sinResponder());
    }

    /** Tabla de pedidos web del periodo, del más reciente al más antiguo. */
    public List<PedidoAdmin> pedidos(LocalDate desde, LocalDate hasta) {
        List<Venta> ventas = ventaRepository.delPeriodo(OrigenVenta.WEB, inicioDe(desde), inicioDe(hasta.plusDays(1)));
        if (ventas.isEmpty()) {
            return List.of();
        }
        Map<Integer, Envio> envios = envioRepository.findByVentaIdIn(ventas.stream().map(Venta::getId).toList()).stream()
                .collect(Collectors.toMap(e -> e.getVenta().getId(), Function.identity()));
        return ventas.stream().map(v -> {
            Envio e = envios.get(v.getId());
            return new PedidoAdmin(v.getCodigoComprobante(),
                    v.getCliente() == null ? "—" : v.getCliente().getNombreCompleto(),
                    v.getFecha(), v.getTotal(), e == null ? BigDecimal.ZERO : e.getCosto(), v.getEstado(),
                    e == null ? null : e.getTipo(), e == null ? null : e.getEstado());
        }).toList();
    }

    /** Tarjetas y gráficos juntos: lo que el panel vuelve a pedir para actualizarse solo. */
    public DatosPanel datos(LocalDate desde, LocalDate hasta) {
        return DatosPanel.de(indicadores(desde, hasta), graficos(pedidos(desde, hasta)));
    }

    /**
     * Series de los gráficos a partir de los pedidos del periodo: estados, ventas pagadas por
     * día (hora de Lima, los {@value #DIAS_GRAFICO} días con ventas más recientes), modalidad
     * de entrega y cumplimiento. Un pedido PAGADO cuenta "en proceso" hasta que su envío
     * llega a ENTREGADO.
     */
    public GraficosPanel graficos(List<PedidoAdmin> pedidos) {
        long pagados = 0;
        long pendientes = 0;
        long anulados = 0;
        long delivery = 0;
        long recojo = 0;
        long entregados = 0;
        long enProceso = 0;
        BigDecimal sumaPagados = BigDecimal.ZERO;
        TreeMap<LocalDate, BigDecimal> ventasPorDia = new TreeMap<>();

        for (PedidoAdmin p : pedidos) {
            switch (p.estado()) {
                case PAGADO -> {
                    pagados++;
                    sumaPagados = sumaPagados.add(p.total());
                    ventasPorDia.merge(p.fecha().atZoneSameInstant(LIMA).toLocalDate(), p.total(), BigDecimal::add);
                }
                case PENDIENTE -> pendientes++;
                case ANULADO -> anulados++;
            }
            if (p.tipoEnvio() == TipoEnvio.DELIVERY) {
                delivery++;
            } else if (p.tipoEnvio() == TipoEnvio.RECOJO_TIENDA) {
                recojo++;
            }
            if (p.estadoEnvio() == EstadoEnvio.ENTREGADO) {
                entregados++;
            } else if (p.estado() == EstadoVenta.PAGADO) {
                enProceso++;
            }
        }

        List<LocalDate> dias = new ArrayList<>(ventasPorDia.keySet());
        List<LocalDate> recientes = dias.subList(Math.max(0, dias.size() - DIAS_GRAFICO), dias.size());
        BigDecimal ticket = pagados == 0 ? BigDecimal.ZERO
                : sumaPagados.divide(BigDecimal.valueOf(pagados), 2, RoundingMode.HALF_UP);
        return new GraficosPanel(
                recientes.stream().map(DIA_MES::format).toList(),
                recientes.stream().map(ventasPorDia::get).toList(),
                ticket, pagados, pendientes, anulados, delivery, recojo, entregados, enProceso);
    }

    private static OffsetDateTime inicioDe(LocalDate dia) {
        return dia.atStartOfDay(LIMA).toOffsetDateTime();
    }
}
