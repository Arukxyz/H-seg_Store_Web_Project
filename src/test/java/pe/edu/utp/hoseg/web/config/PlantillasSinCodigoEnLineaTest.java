package pe.edu.utp.hoseg.web.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La Content-Security-Policy (SEG-07, SecurityConfig.POLITICA_CSP) solo permite scripts
 * propios: un &lt;script&gt; en línea o un atributo onclick/onerror en una plantilla
 * dejaría de funcionar en el navegador sin que ningún otro test lo note. Esta prueba
 * recorre las plantillas y avisa antes.
 */
class PlantillasSinCodigoEnLineaTest {

    private static final Path PLANTILLAS = Path.of("src/main/resources/templates");

    /** &lt;script&gt; sin src ni th:src (los type="application/json" son datos, no código). */
    private static final Pattern SCRIPT_EN_LINEA =
            Pattern.compile("<script(?![^>]*\\b(?:th:)?src=)(?![^>]*type=\"application/json\")[^>]*>");

    /** Manejadores de eventos en atributos: onclick="", onerror="", th:onclick=""... */
    private static final Pattern MANEJADOR_EN_LINEA = Pattern.compile("\\s(?:th:)?on[a-z]+=\"");

    @Test
    void ningunaPlantillaTieneScriptsNiManejadoresEnLinea() throws IOException {
        List<String> hallazgos = new ArrayList<>();
        try (Stream<Path> archivos = Files.walk(PLANTILLAS)) {
            for (Path archivo : archivos.filter(p -> p.toString().endsWith(".html")).toList()) {
                String html = Files.readString(archivo, StandardCharsets.UTF_8);
                buscar(SCRIPT_EN_LINEA, html, archivo, hallazgos);
                buscar(MANEJADOR_EN_LINEA, html, archivo, hallazgos);
            }
        }
        assertThat(hallazgos)
                .as("Mover este código a static/js/: la CSP no permite JavaScript en línea")
                .isEmpty();
    }

    private static void buscar(Pattern patron, String html, Path archivo, List<String> hallazgos) {
        Matcher m = patron.matcher(html);
        while (m.find()) {
            int linea = (int) html.substring(0, m.start()).lines().count();
            hallazgos.add(PLANTILLAS.relativize(archivo) + ":" + Math.max(linea, 1) + " → " + m.group().trim());
        }
    }
}
