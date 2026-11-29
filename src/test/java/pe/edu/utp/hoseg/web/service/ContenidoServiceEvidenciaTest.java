package pe.edu.utp.hoseg.web.service;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import pe.edu.utp.hoseg.web.dto.FotoEvidencia;
import pe.edu.utp.hoseg.web.repository.ContenidoWebRepository;
import pe.edu.utp.hoseg.web.repository.UsuarioRepository;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;

/** Galería de evidencia: la lista fotos-evidencia.txt y la base configurable de las fotos. */
class ContenidoServiceEvidenciaTest {

    private static final String BUCKET = "https://abc.supabase.co/storage/v1/object/public/imagenes";

    private static ContenidoService servicio(String base, Resource lista) {
        return new ContenidoService(mock(ContenidoWebRepository.class), mock(UsuarioRepository.class), base, lista);
    }

    private static Resource lista(String texto) {
        return new ByteArrayResource(texto.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void sigueElOrdenDeLaListaEIgnoraComentariosYLineasVacias() {
        List<FotoEvidencia> fotos = servicio("/images", lista("""
                # comentario
                02-segunda.jpg

                  01-primera.jpg \s
                """)).fotosEvidencia();

        assertThat(fotos).extracting(FotoEvidencia::url)
                .containsExactly("/images/evidencia/02-segunda.jpg", "/images/evidencia/01-primera.jpg");
        assertThat(fotos).extracting(FotoEvidencia::pie).containsExactly("Segunda", "Primera");
    }

    @Test
    void conElBucketLasUrlsSonAbsolutasYCodificanLasTildes() {
        List<FotoEvidencia> fotos = servicio(BUCKET + "/", lista("04-Niños-en-los-Andes.jpg")).fotosEvidencia();

        assertThat(fotos).singleElement().satisfies(f -> {
            assertThat(f.url()).isEqualTo(BUCKET + "/evidencia/04-Ni%C3%B1os-en-los-Andes.jpg");
            assertThat(f.pie()).isEqualTo("Niños en los Andes");
        });
    }

    @Test
    void elPieEscritoEnLaListaPermiteTildesAunqueElArchivoNoLasLleve() {
        List<FotoEvidencia> fotos = servicio(BUCKET, lista("""
                04-Ninos-en-los-Andes.jpg | Niños en los Andes
                05-sin-pie.jpg |
                """)).fotosEvidencia();

        assertThat(fotos).extracting(FotoEvidencia::url)
                .containsExactly(BUCKET + "/evidencia/04-Ninos-en-los-Andes.jpg", BUCKET + "/evidencia/05-sin-pie.jpg");
        assertThat(fotos).extracting(FotoEvidencia::pie).containsExactly("Niños en los Andes", "Sin pie");
    }

    @Test
    void sinListaNoHayGaleria() {
        assertThat(servicio("/images", new ClassPathResource("no-existe.txt")).fotosEvidencia()).isEmpty();
        assertThat(servicio("/images", null).fotosEvidencia()).isEmpty();
        assertThat(servicio("/images", lista("# solo comentarios\n")).fotosEvidencia()).isEmpty();
    }

    /**
     * Mientras las fotos vivan en static/images/evidencia/, cada nombre de la lista real debe
     * coincidir con un archivo (tildes y mayúsculas incluidas). Si la carpeta ya no existe
     * porque las fotos pasaron al bucket, la comprobación no aplica.
     */
    @Test
    void laListaRealCoincideConLosArchivosLocales() {
        assumeTrue(new ClassPathResource("static/images/evidencia/").exists(), "fotos fuera del proyecto");
        List<FotoEvidencia> fotos = servicio("", new ClassPathResource("fotos-evidencia.txt")).fotosEvidencia();

        assertThat(fotos).isNotEmpty().allSatisfy(f -> {
            String archivo = URLDecoder.decode(f.url().substring("/evidencia/".length()), StandardCharsets.UTF_8);
            assertThat(new ClassPathResource("static/images/evidencia/" + archivo).exists())
                    .as("falta static/images/evidencia/%s", archivo).isTrue();
        });
    }
}
