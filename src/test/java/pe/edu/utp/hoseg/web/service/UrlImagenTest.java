package pe.edu.utp.hoseg.web.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UrlImagenTest {

    private static final String BUCKET = "https://abc.supabase.co/storage/v1/object/public/imagenes";

    @Test
    void laBaseQuedaSinBarraFinal() {
        assertThat(UrlImagen.base(BUCKET + "//")).isEqualTo(BUCKET);
        assertThat(UrlImagen.base(" /images/ ")).isEqualTo("/images");
        assertThat(UrlImagen.base(null)).isEmpty();
    }

    @Test
    void lasRutasRelativasSeCuelganDeLaBaseYLasDemasSeRespetan() {
        assertThat(UrlImagen.resolver(BUCKET, "productos/HSG-CAS-001.jpg")).isEqualTo(BUCKET + "/productos/HSG-CAS-001.jpg");
        assertThat(UrlImagen.resolver(BUCKET, " https://otro.cdn/foto.png ")).isEqualTo("https://otro.cdn/foto.png");
        assertThat(UrlImagen.resolver(BUCKET, "http://otro.cdn/foto.png")).isEqualTo("http://otro.cdn/foto.png");
        assertThat(UrlImagen.resolver(BUCKET, "/images/hero-cusco.jpg")).isEqualTo("/images/hero-cusco.jpg");
        assertThat(UrlImagen.resolver(BUCKET, "  ")).isNull();
        assertThat(UrlImagen.resolver(BUCKET, null)).isNull();
    }
}
