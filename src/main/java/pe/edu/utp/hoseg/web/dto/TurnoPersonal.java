package pe.edu.utp.hoseg.web.dto;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Turno vigente de un miembro del personal, leído del JWT de su cookie de
 * turno ya verificado (firma, emisor y vencimiento). Lo muestra la cabecera
 * del panel: cuenta regresiva y el modal "Mi turno".
 *
 * @param token     el JWT tal cual, para usarlo en la API con "Authorization: Bearer"
 * @param usuario   claim "sub"
 * @param rol       claim "roles"
 * @param emitidoEn claim "iat"
 * @param venceEn   claim "exp"
 */
public record TurnoPersonal(String token, String usuario, String rol, Instant emitidoEn, Instant venceEn) {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    /** Segundos que le quedan al turno (nunca negativo). */
    public long segundosRestantes() {
        return Math.max(0, Duration.between(Instant.now(), venceEn).toSeconds());
    }

    /** Duración total del turno, de "iat" a "exp". */
    public long segundosTotales() {
        return Duration.between(emitidoEn, venceEn).toSeconds();
    }

    public ZonedDateTime emitidoEnLima() {
        return emitidoEn.atZone(LIMA);
    }

    public ZonedDateTime venceEnLima() {
        return venceEn.atZone(LIMA);
    }

    /** "8 h", "2 min", "1 h 30 min". */
    public String duracionTexto() {
        Duration total = Duration.ofSeconds(segundosTotales());
        long horas = total.toHours();
        long minutos = total.toMinutesPart();
        if (horas == 0) {
            return Math.max(minutos, 1) + " min";
        }
        return minutos == 0 ? horas + " h" : horas + " h " + minutos + " min";
    }
}
