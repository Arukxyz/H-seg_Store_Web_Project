package pe.edu.utp.hoseg.web.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import pe.edu.utp.hoseg.web.model.RolUsuario;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Emite el JWT del personal. La vigencia es el turno de cada rol: pasado ese
 * tiempo el token vence (claim "exp") y hay que volver a iniciar sesión.
 *
 * Es el mismo token para la API (cabecera "Authorization: Bearer", ver
 * ApiSecurityConfig) y para el panel web (cookie de turno, ver
 * TurnoPersonalService). Las duraciones usan el formato de Spring: 8h, 90m, 2m.
 */
@Component
public class JwtPersonalService {

    private final JwtEncoder codificador;
    private final Duration turnoAdministrador;
    private final Duration turnoLogistica;
    private final Duration turnoGestorImpacto;

    public JwtPersonalService(JwtEncoder codificador,
            @Value("${hoseg.jwt.personal.duracion-administrador:8h}") String turnoAdministrador,
            @Value("${hoseg.jwt.personal.duracion-logistica:8h}") String turnoLogistica,
            @Value("${hoseg.jwt.personal.duracion-gestor-impacto:8h}") String turnoGestorImpacto) {
        this.codificador = codificador;
        this.turnoAdministrador = DurationStyle.detectAndParse(turnoAdministrador);
        this.turnoLogistica = DurationStyle.detectAndParse(turnoLogistica);
        this.turnoGestorImpacto = DurationStyle.detectAndParse(turnoGestorImpacto);
    }

    /** Token emitido: el valor, cuándo vence y cuántos segundos dura. */
    public record TokenEmitido(String token, Instant expiraEn, long segundos) {
    }

    public TokenEmitido emitir(AdministradorAutenticado personal) {
        Instant ahora = Instant.now();
        Duration vigencia = turnoDe(personal.rol());
        Instant vence = ahora.plus(vigencia);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ApiSecurityConfig.EMISOR)
                .subject(personal.username())
                .issuedAt(ahora)
                .expiresAt(vence)
                .claim("roles", List.of(personal.rol().name()))
                .claim("nombre", personal.nombre())
                .claim("uid", personal.id())
                .build();
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = codificador.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new TokenEmitido(token, vence, vigencia.toSeconds());
    }

    private Duration turnoDe(RolUsuario rol) {
        return switch (rol) {
            case ADMINISTRADOR -> turnoAdministrador;
            case LOGISTICA -> turnoLogistica;
            case GESTOR_IMPACTO -> turnoGestorImpacto;
            default -> throw new IllegalArgumentException("El rol " + rol + " no usa el portal web");
        };
    }
}
