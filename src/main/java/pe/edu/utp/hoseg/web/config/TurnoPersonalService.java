package pe.edu.utp.hoseg.web.config;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import pe.edu.utp.hoseg.web.config.JwtPersonalService.TokenEmitido;
import pe.edu.utp.hoseg.web.dto.TurnoPersonal;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Turno del personal en el panel web, gobernado por un JWT.
 *
 * Al iniciar sesión (SecurityConfig) se emite el mismo JWT que entrega
 * POST /auth/login y se guarda en la cookie HOSEG_TURNO. En cada petición al
 * panel, TurnoJwtFilter lo verifica con el JwtDecoder de ApiSecurityConfig
 * (firma HS256, emisor y vencimiento) y comprueba que sea del mismo usuario y
 * rol que la sesión. Si falta, venció o fue alterado, la sesión se cierra.
 *
 * La cookie es HttpOnly (ningún script la lee) y SameSite=Strict (no viaja en
 * peticiones de otros sitios). Su Max-Age es la duración del turno: al vencer,
 * el navegador la descarta sola.
 */
@Component
public class TurnoPersonalService {

    public static final String COOKIE = "HOSEG_TURNO";

    private final JwtPersonalService jwtPersonalService;
    private final JwtDecoder jwtDecoder;

    public TurnoPersonalService(JwtPersonalService jwtPersonalService, JwtDecoder jwtDecoder) {
        this.jwtPersonalService = jwtPersonalService;
        this.jwtDecoder = jwtDecoder;
    }

    /** Emite el token del turno y devuelve la cookie que lo lleva. */
    public Cookie abrir(AdministradorAutenticado personal, HttpServletRequest request) {
        TokenEmitido emitido = jwtPersonalService.emitir(personal);
        return cookie(emitido.token(), (int) emitido.segundos(), request);
    }

    /** Cookie vacía con Max-Age 0: el navegador borra la del turno. */
    public Cookie cerrar(HttpServletRequest request) {
        return cookie("", 0, request);
    }

    /**
     * El turno vigente de este miembro del personal, o vacío si la cookie falta,
     * la firma no coincide, venció, o es de otro usuario o rol.
     */
    public Optional<TurnoPersonal> vigente(HttpServletRequest request, AdministradorAutenticado personal) {
        Optional<String> token = leerCookie(request);
        if (token.isEmpty()) {
            return Optional.empty();
        }
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(token.get());
        } catch (JwtException e) {
            return Optional.empty();
        }
        // El decodificador tolera 60 s de desfase de reloj; el turno no.
        Instant vence = jwt.getExpiresAt();
        if (vence == null || !vence.isAfter(Instant.now()) || jwt.getIssuedAt() == null) {
            return Optional.empty();
        }
        List<String> roles = jwt.getClaimAsStringList("roles");
        String rol = personal.rol().name();
        if (!personal.username().equals(jwt.getSubject()) || roles == null || !roles.contains(rol)) {
            return Optional.empty();
        }
        return Optional.of(new TurnoPersonal(token.get(), jwt.getSubject(), rol, jwt.getIssuedAt(), vence));
    }

    private static Optional<String> leerCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(c -> COOKIE.equals(c.getName()))
                .map(Cookie::getValue)
                .filter(v -> v != null && !v.isBlank())
                .findFirst();
    }

    private static Cookie cookie(String valor, int segundos, HttpServletRequest request) {
        Cookie cookie = new Cookie(COOKIE, valor);
        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure());
        // Misma ruta que usa el logout de Spring Security al borrar cookies
        cookie.setPath(request.getContextPath() + "/");
        cookie.setMaxAge(segundos);
        cookie.setAttribute("SameSite", "Strict");
        return cookie;
    }
}
