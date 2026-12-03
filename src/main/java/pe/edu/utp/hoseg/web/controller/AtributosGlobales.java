package pe.edu.utp.hoseg.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import pe.edu.utp.hoseg.web.config.TurnoJwtFilter;
import pe.edu.utp.hoseg.web.dto.EnlaceNavegacion;
import pe.edu.utp.hoseg.web.dto.TurnoPersonal;
import pe.edu.utp.hoseg.web.service.CarritoService;
import pe.edu.utp.hoseg.web.service.UrlImagen;

import java.util.List;

/** Datos que necesitan todas las vistas (navbar y footer). */
@ControllerAdvice
public class AtributosGlobales {

    /**
     * Destinos del menú principal, en orden. Nosotros no lleva icono: el óvalo
     * móvil tiene sitio para cinco y el quinto es Cuenta (lo añade navbar.html).
     */
    private static final List<EnlaceNavegacion> MENU_PRINCIPAL = List.of(
            new EnlaceNavegacion("inicio", "Inicio", "/", "bi-house"),
            new EnlaceNavegacion("tienda", "Tienda", "/tienda", "bi-bag"),
            new EnlaceNavegacion("cafe", "Café", "/cafe", "bi-cup-hot"),
            new EnlaceNavegacion("impacto", "Impacto", "/#impacto", "bi-activity"),
            new EnlaceNavegacion("nosotros", "Nosotros", "/nosotros", null));

    private final CarritoService carritoService;
    private final String rutaConsulta;
    private final String urlImagenes;

    public AtributosGlobales(CarritoService carritoService,
                             @Value("${hoseg.consulta.ruta}") String rutaConsulta,
                             @Value("${hoseg.imagenes.base-url:/images}") String urlImagenes) {
        this.carritoService = carritoService;
        this.rutaConsulta = rutaConsulta;
        this.urlImagenes = UrlImagen.base(urlImagenes);
    }

    /** Contador del badge del carrito. */
    @ModelAttribute("carritoUnidades")
    public int carritoUnidades() {
        return carritoService.totalUnidades();
    }

    /** Ruta del portal de consulta; debe coincidir con la que imprime el QR del escritorio. */
    @ModelAttribute("rutaConsulta")
    public String rutaConsulta() {
        return rutaConsulta;
    }

    /**
     * Base de las fotos de contenido (locales, evidencia): "/images" o la URL pública del
     * bucket. En la plantilla: {@code @{|${urlImagenes}/locales/${l.clave()}.jpg|}}.
     */
    @ModelAttribute("urlImagenes")
    public String urlImagenes() {
        return urlImagenes;
    }

    @ModelAttribute("menuPrincipal")
    public List<EnlaceNavegacion> menuPrincipal() {
        return MENU_PRINCIPAL;
    }

    /**
     * Turno del personal ya verificado por TurnoJwtFilter (null fuera del panel):
     * cuenta regresiva y modal "Mi turno" de layout/admin.html.
     */
    @ModelAttribute("turno")
    public TurnoPersonal turno(HttpServletRequest request) {
        return (TurnoPersonal) request.getAttribute(TurnoJwtFilter.ATRIBUTO);
    }
}
