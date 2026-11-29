package pe.edu.utp.hoseg.web.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * Pruebas unitarias de JwtTokenProvider (SEG-04): el token del QR de cada boleta.
 * Cubre la firma, la validación y el rechazo de tokens expirados, alterados, firmados
 * con otra clave o sin firmar.
 */
class JwtTokenProviderTest {

    private static final String CLAVE = "clave-de-prueba-jwt-hoseg-web-0123456789-abcdefghijklmnopqrstuvwxyz";
    private static final String OTRA_CLAVE = "otra-clave-de-prueba-jwt-hoseg-web-9876543210-zyxwvutsrqponmlkjihgf";
    private static final String COMPROBANTE = "WEB-000126";

    private final JwtTokenProvider proveedor = new JwtTokenProvider(CLAVE, 365);
    private final SecretKey llave = Keys.hmacShaKeyFor(CLAVE.getBytes(StandardCharsets.UTF_8));

    // ---------- Firma ----------

    @Test
    void generaUnJwsFirmadoConHmac() {
        String token = proveedor.generarTokenComprobante(COMPROBANTE);

        String[] partes = token.split("\\.");
        assertThat(partes).hasSize(3);
        assertThat(partes[2]).isNotBlank();   // la firma
        String cabecera = new String(Base64.getUrlDecoder().decode(partes[0]), StandardCharsets.UTF_8);
        assertThat(cabecera).containsPattern("\"alg\":\"HS(256|384|512)\"");
    }

    @Test
    void llevaElComprobanteElTipoYUnaExpiracionDe365Dias() {
        Instant antes = Instant.now();
        String token = proveedor.generarTokenComprobante(COMPROBANTE);

        Claims claims = Jwts.parser().verifyWith(llave).build().parseSignedClaims(token).getPayload();

        assertThat(claims.getSubject()).isEqualTo(COMPROBANTE);
        assertThat(claims.get("tipo", String.class)).isEqualTo("BOLETA_IMPACTO");
        assertThat(claims.getExpiration().toInstant())
                .isCloseTo(antes.plus(Duration.ofDays(365)), within(5, ChronoUnit.SECONDS));
    }

    // ---------- Validación ----------

    @Test
    void unTokenPropioEsValidoYDevuelveElComprobante() {
        String token = proveedor.generarTokenComprobante(COMPROBANTE);
        assertThat(proveedor.validarYExtraerComprobante(token)).contains(COMPROBANTE);
    }

    @Test
    void toleraEspaciosAlrededorDelToken() {
        String token = proveedor.generarTokenComprobante(COMPROBANTE);
        assertThat(proveedor.validarYExtraerComprobante("  " + token + "\n")).contains(COMPROBANTE);
    }

    @Test
    void otraInstanciaConLaMismaClaveLoValida() {
        // Lo que imprime una boleta hoy debe valer tras reiniciar el servidor
        String token = proveedor.generarTokenComprobante(COMPROBANTE);
        assertThat(new JwtTokenProvider(CLAVE, 365).validarYExtraerComprobante(token)).contains(COMPROBANTE);
    }

    @Test
    void nuloVacioOBasuraNoSonValidos() {
        assertThat(proveedor.validarYExtraerComprobante(null)).isEmpty();
        assertThat(proveedor.validarYExtraerComprobante("")).isEmpty();
        assertThat(proveedor.validarYExtraerComprobante("   ")).isEmpty();
        assertThat(proveedor.validarYExtraerComprobante("esto-no-es-un-jwt")).isEmpty();
        assertThat(proveedor.validarYExtraerComprobante("a.b.c")).isEmpty();
    }

    // ---------- Expirado ----------

    @Test
    void unTokenExpiradoSeRechaza() {
        Instant hace2Dias = Instant.now().minus(Duration.ofDays(2));
        String vencido = Jwts.builder()
                .subject(COMPROBANTE)
                .claim("tipo", "BOLETA_IMPACTO")
                .issuedAt(Date.from(hace2Dias))
                .expiration(Date.from(hace2Dias.plus(Duration.ofDays(1))))
                .signWith(llave)
                .compact();

        assertThat(proveedor.validarYExtraerComprobante(vencido)).isEmpty();
    }

    @Test
    void conUnaVigenciaYaCumplidaElTokenNaceVencido() {
        JwtTokenProvider vencido = new JwtTokenProvider(CLAVE, -1);
        String token = vencido.generarTokenComprobante(COMPROBANTE);
        assertThat(vencido.validarYExtraerComprobante(token)).isEmpty();
    }

    // ---------- Alterado ----------

    @Test
    void cambiarElComprobanteDelPayloadInvalidaLaFirma() {
        String token = proveedor.generarTokenComprobante(COMPROBANTE);
        String[] partes = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8);
        String falso = payload.replace(COMPROBANTE, "WEB-000001");
        assertThat(falso).isNotEqualTo(payload);

        String alterado = partes[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(falso.getBytes(StandardCharsets.UTF_8))
                + "." + partes[2];

        assertThat(proveedor.validarYExtraerComprobante(alterado)).isEmpty();
    }

    @Test
    void cambiarUnCaracterDeLaFirmaLaInvalida() {
        String token = proveedor.generarTokenComprobante(COMPROBANTE);
        int i = token.lastIndexOf('.') + 5;   // dentro de la firma, lejos del último carácter (bits de relleno)
        char cambiado = token.charAt(i) == 'A' ? 'B' : 'A';
        String alterado = token.substring(0, i) + cambiado + token.substring(i + 1);

        assertThat(proveedor.validarYExtraerComprobante(alterado)).isEmpty();
    }

    @Test
    void unTokenFirmadoConOtraClaveSeRechaza() {
        String ajeno = new JwtTokenProvider(OTRA_CLAVE, 365).generarTokenComprobante(COMPROBANTE);
        assertThat(proveedor.validarYExtraerComprobante(ajeno)).isEmpty();
    }

    @Test
    void unTokenSinFirmaSeRechaza() {
        // alg "none": cualquiera podría escribirlo; parseSignedClaims lo rechaza
        String sinFirma = Jwts.builder().subject(COMPROBANTE).claim("tipo", "BOLETA_IMPACTO").compact();
        assertThat(proveedor.validarYExtraerComprobante(sinFirma)).isEmpty();
    }

    // ---------- Clave ----------

    @Test
    void unaClaveDeMenosDe256BitsNoSeAcepta() {
        // SEG-01: la aplicación no arranca con una clave débil (HMAC-SHA exige 32 bytes o más)
        assertThatThrownBy(() -> new JwtTokenProvider("clave-corta", 365))
                .isInstanceOf(WeakKeyException.class);
    }
}
