package pe.edu.utp.hoseg.web.dto;

import java.math.BigDecimal;

/**
 * Lo que consulta el panel cada pocos segundos (GET /admin/panel/datos) para
 * actualizar tarjetas y gráficos sin recargar. Mismos datos que la vista.
 *
 * @param impacto texto de la tarjeta "Impacto generado" ("2 abrigos + 1 árbol" o "Sin impacto aún")
 */
public record DatosPanel(
        long pedidosHoy,
        long pendientesDePago,
        BigDecimal montoVendido,
        String impacto,
        long mensajesNuevos,
        long reclamosSinResponder,
        GraficosPanel graficos) {

    public static DatosPanel de(IndicadoresPanel indicadores, GraficosPanel graficos) {
        return new DatosPanel(
                indicadores.pedidosHoy(),
                indicadores.pendientesDePago(),
                indicadores.montoVendido(),
                indicadores.impactoGenerado().tieneImpacto() ? indicadores.impactoGenerado().getTexto() : "Sin impacto aún",
                indicadores.mensajesNuevos(),
                indicadores.reclamosSinResponder(),
                graficos);
    }
}
