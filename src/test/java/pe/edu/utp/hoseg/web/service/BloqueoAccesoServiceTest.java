package pe.edu.utp.hoseg.web.service;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import pe.edu.utp.hoseg.web.repository.ClienteRepository;
import pe.edu.utp.hoseg.web.repository.UsuarioRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Pruebas unitarias de BloqueoAccesoService (SEG-04).
 *
 * <p>El conteo de intentos y la hora de desbloqueo los calcula Postgres en
 * ClienteRepository / UsuarioRepository (now() + make_interval). Aquí los repositorios
 * son mocks de Mockito que reproducen esas dos consultas con un reloj que la prueba
 * controla, así se verifica el contrato del servicio: 3 intentos → 5 minutos de bloqueo,
 * y al pasar los 5 minutos la cuenta vuelve a estar libre. Las consultas SQL en sí no se
 * ejecutan (eso pediría una prueba de integración contra Postgres).</p>
 */
@ExtendWith(MockitoExtension.class)
class BloqueoAccesoServiceTest {

    private static final String EMAIL = "ana@correo.pe";
    private static final String USUARIO = "admin";

    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    private BloqueoAccesoService servicio;
    private BaseSimulada base;

    @BeforeEach
    void preparar() {
        servicio = new BloqueoAccesoService(clienteRepository, usuarioRepository);
        base = new BaseSimulada();
        // Mismas reglas que las consultas nativas de los repositorios
        lenient().when(clienteRepository.registrarIntentoFallido(anyString(), anyInt(), anyInt()))
                .thenAnswer(i -> base.registrarFallo(i.getArgument(0), i.getArgument(1), i.getArgument(2)));
        lenient().when(clienteRepository.minutosDeBloqueo(anyString()))
                .thenAnswer(i -> base.minutosDeBloqueo(i.getArgument(0)));
        lenient().when(clienteRepository.reiniciarIntentos(anyString()))
                .thenAnswer(i -> base.reiniciar(i.getArgument(0)));
        lenient().when(usuarioRepository.registrarIntentoFallido(anyString(), anyInt(), anyInt()))
                .thenAnswer(i -> base.registrarFallo(i.getArgument(0), i.getArgument(1), i.getArgument(2)));
        lenient().when(usuarioRepository.minutosDeBloqueo(anyString()))
                .thenAnswer(i -> base.minutosDeBloqueo(i.getArgument(0)));
    }

    // ---------- Bloqueo tras 3 intentos ----------

    @Test
    void losDosPrimerosFallosNoBloquean() {
        assertThat(servicio.falloDeCliente(EMAIL)).isEmpty();
        assertThat(servicio.falloDeCliente(EMAIL)).isEmpty();
        assertThat(servicio.minutosDeBloqueoDeCliente(EMAIL)).isEmpty();
    }

    @Test
    void elTercerFalloBloqueaCincoMinutos() {
        servicio.falloDeCliente(EMAIL);
        servicio.falloDeCliente(EMAIL);

        assertThat(servicio.falloDeCliente(EMAIL)).contains(BloqueoAccesoService.MINUTOS_BLOQUEO);
        assertThat(servicio.minutosDeBloqueoDeCliente(EMAIL)).contains(5);
    }

    @Test
    void lePasaALaBaseElMaximoDeTresIntentosYCincoMinutos() {
        servicio.falloDeCliente(EMAIL);
        servicio.falloDeUsuario(USUARIO);

        assertThat(BloqueoAccesoService.MAX_INTENTOS).isEqualTo(3);
        assertThat(BloqueoAccesoService.MINUTOS_BLOQUEO).isEqualTo(5);
        verify(clienteRepository).registrarIntentoFallido(EMAIL, 3, 5);
        verify(usuarioRepository).registrarIntentoFallido(USUARIO, 3, 5);
    }

    @Test
    void elPersonalDelPanelSeBloqueaConLasMismasReglas() {
        assertThat(servicio.falloDeUsuario(USUARIO)).isEmpty();
        assertThat(servicio.falloDeUsuario(USUARIO)).isEmpty();
        assertThat(servicio.falloDeUsuario(USUARIO)).contains(5);
        assertThat(servicio.minutosDeBloqueoDeUsuario(USUARIO)).contains(5);
    }

    @Test
    void unIngresoCorrectoReiniciaLosIntentos() {
        servicio.falloDeCliente(EMAIL);
        servicio.falloDeCliente(EMAIL);

        servicio.ingresoDeCliente(EMAIL);

        verify(clienteRepository).reiniciarIntentos(EMAIL);
        // Tras reiniciar, hacen falta otros 3 fallos para bloquear
        assertThat(servicio.falloDeCliente(EMAIL)).isEmpty();
        assertThat(servicio.falloDeCliente(EMAIL)).isEmpty();
        assertThat(servicio.falloDeCliente(EMAIL)).contains(5);
    }

    // ---------- Desbloqueo a los 5 minutos ----------

    @Test
    void sigueBloqueadoAntesDeLosCincoMinutos() {
        bloquear(EMAIL);

        base.avanzar(Duration.ofMinutes(4));

        assertThat(servicio.minutosDeBloqueoDeCliente(EMAIL)).contains(1);
    }

    @Test
    void quedaLibreAlCumplirseLosCincoMinutos() {
        bloquear(EMAIL);

        base.avanzar(Duration.ofMinutes(5));

        assertThat(servicio.minutosDeBloqueoDeCliente(EMAIL)).isEmpty();
    }

    @Test
    void losMinutosRestantesSeRedondeanHaciaArriba() {
        bloquear(EMAIL);

        base.avanzar(Duration.ofSeconds(30));

        // Quedan 4 min 30 s: el aviso dice 5, nunca "0 minutos" mientras siga bloqueado
        assertThat(servicio.minutosDeBloqueoDeCliente(EMAIL)).contains(5);
    }

    @Test
    void unBloqueoNoAfectaAOtraCuenta() {
        bloquear(EMAIL);

        assertThat(servicio.minutosDeBloqueoDeCliente("otra@correo.pe")).isEmpty();
        assertThat(servicio.falloDeCliente("otra@correo.pe")).isEmpty();
    }

    private void bloquear(String email) {
        for (int i = 0; i < BloqueoAccesoService.MAX_INTENTOS; i++) {
            servicio.falloDeCliente(email);
        }
        assertThat(servicio.minutosDeBloqueoDeCliente(email)).contains(5);
    }

    // ---------- Alerta tras 10 fallos por IP ----------

    @Nested
    class AlertaPorIp {

        private final Logger auditoria = (Logger) LoggerFactory.getLogger("hoseg.auditoria");
        private final ListAppender<ILoggingEvent> registro = new ListAppender<>();

        @BeforeEach
        void escucharAuditoria() {
            registro.start();
            auditoria.addAppender(registro);
        }

        @AfterEach
        void dejarDeEscuchar() {
            auditoria.detachAppender(registro);
        }

        private List<ILoggingEvent> alertas() {
            return registro.list.stream()
                    .filter(e -> e.getLevel() == Level.WARN)
                    .filter(e -> e.getFormattedMessage().startsWith("Posible fuerza bruta"))
                    .toList();
        }

        @Test
        void nueveFallosDesdeLaMismaIpNoAlertan() {
            fallos("203.0.113.7", 9);
            assertThat(alertas()).isEmpty();
        }

        @Test
        void elDecimoFalloDejaUnaAlertaConLaIp() {
            fallos("203.0.113.7", 10);

            assertThat(alertas()).singleElement().satisfies(e -> {
                assertThat(e.getFormattedMessage())
                        .contains("203.0.113.7")
                        .contains(String.valueOf(BloqueoAccesoService.UMBRAL_ALERTA_POR_IP))
                        .contains(BloqueoAccesoService.MINUTOS_VENTANA_IP + " min");
            });
        }

        @Test
        void avisaUnaSolaVezPorVentanaAunqueSigaFallando() {
            fallos("203.0.113.7", 25);
            assertThat(alertas()).hasSize(1);
        }

        @Test
        void cadaIpSeCuentaPorSeparado() {
            fallos("203.0.113.7", 9);
            fallos("198.51.100.4", 9);
            assertThat(alertas()).isEmpty();

            fallos("198.51.100.4", 1);
            assertThat(alertas()).singleElement()
                    .satisfies(e -> assertThat(e.getFormattedMessage()).contains("198.51.100.4"));
        }

        @Test
        void ipVaciaONulaSeIgnora() {
            for (int i = 0; i < 20; i++) {
                servicio.registrarIntentoFallidoDesdeIp(null);
                servicio.registrarIntentoFallidoDesdeIp("  ");
            }
            assertThat(alertas()).isEmpty();
        }

        @Test
        void elConteoPorIpSoloUsaMemoriaYNoTocaLaBase() {
            fallos("203.0.113.7", 10);

            verifyNoInteractions(clienteRepository, usuarioRepository);
            // Solo deja la IP: nunca correos ni contraseñas en el log de auditoría
            assertThat(registro.list).noneMatch(e -> e.getFormattedMessage().contains("@"));
        }

        @Test
        void elBloqueoDeUnaCuentaQuedaEnLaAuditoria() {
            servicio.falloDeCliente(EMAIL);
            servicio.falloDeCliente(EMAIL);
            servicio.falloDeCliente(EMAIL);

            assertThat(registro.list).anySatisfy(e -> {
                assertThat(e.getLevel()).isEqualTo(Level.WARN);
                assertThat(e.getFormattedMessage()).contains("bloqueada 5 min tras 3 intentos");
            });
            verify(usuarioRepository, never()).registrarIntentoFallido(anyString(), anyInt(), anyInt());
        }

        private void fallos(String ip, int veces) {
            for (int i = 0; i < veces; i++) {
                servicio.registrarIntentoFallidoDesdeIp(ip);
            }
        }
    }

    /**
     * Las dos consultas de bloqueo de los repositorios, en memoria y con un reloj que la
     * prueba adelanta a voluntad (en producción es el now() de Postgres).
     */
    private static final class BaseSimulada {

        private Instant ahora = Instant.parse("2026-11-28T15:00:00Z");
        private final Map<String, Integer> intentos = new HashMap<>();
        private final Map<String, Instant> bloqueadoHasta = new HashMap<>();

        /** update ... set intentos_fallidos = intentos_fallidos + 1, bloqueado_hasta = case ... */
        int registrarFallo(String cuenta, int maximo, int minutos) {
            int total = intentos.merge(cuenta, 1, Integer::sum);
            if (total >= maximo) {
                bloqueadoHasta.put(cuenta, ahora.plus(Duration.ofMinutes(minutos)));
            } else {
                bloqueadoHasta.remove(cuenta);
            }
            return 1;
        }

        /** select ceil(extract(epoch from (bloqueado_hasta - now())) / 60) ... where bloqueado_hasta > now() */
        Optional<Integer> minutosDeBloqueo(String cuenta) {
            Instant hasta = bloqueadoHasta.get(cuenta);
            if (hasta == null || !hasta.isAfter(ahora)) {
                return Optional.empty();
            }
            long segundos = Duration.between(ahora, hasta).toSeconds();
            return Optional.of((int) Math.ceil(segundos / 60.0));
        }

        int reiniciar(String cuenta) {
            intentos.remove(cuenta);
            bloqueadoHasta.remove(cuenta);
            return 1;
        }

        void avanzar(Duration tiempo) {
            ahora = ahora.plus(tiempo);
        }
    }
}
