package pe.edu.utp.hoseg.web.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.edu.utp.hoseg.web.dto.TurnoPersonal;

import java.io.IOException;
import java.util.Optional;

/**
 * Verifica el JWT del turno en cada petición del panel del personal
 * (/admin, /logistica, /gestion-impacto). Solo actúa si hay un miembro del
 * personal con sesión: si su token falta, venció o fue alterado, cierra la
 * sesión, borra la cookie y lo lleva al login con el aviso de turno terminado.
 *
 * Si el turno es válido, lo deja en la petición para que la cabecera del panel
 * muestre la cuenta regresiva (AtributosGlobales lo pasa al modelo).
 *
 * No es un @Component a propósito: así Spring Boot no lo registra también como
 * filtro de todo el sitio. Lo crea SecurityConfig dentro de la cadena del personal.
 */
public class TurnoJwtFilter extends OncePerRequestFilter {

    /** Atributo de la petición con el TurnoPersonal vigente. */
    public static final String ATRIBUTO = "hoseg.turnoPersonal";

    private final TurnoPersonalService turnoPersonalService;

    public TurnoJwtFilter(TurnoPersonalService turnoPersonalService) {
        this.turnoPersonalService = turnoPersonalService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        return ruta.equals("/admin/login") || ruta.equals("/admin/logout");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.getPrincipal() instanceof AdministradorAutenticado personal) {
            Optional<TurnoPersonal> turno = turnoPersonalService.vigente(request, personal);
            if (turno.isEmpty()) {
                new SecurityContextLogoutHandler().logout(request, response, autenticacion);
                response.addCookie(turnoPersonalService.cerrar(request));
                response.sendRedirect(request.getContextPath() + "/admin/login?turnoVencido");
                return;
            }
            request.setAttribute(ATRIBUTO, turno.get());
        }
        chain.doFilter(request, response);
    }
}
