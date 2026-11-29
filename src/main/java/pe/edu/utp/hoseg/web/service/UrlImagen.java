package pe.edu.utp.hoseg.web.service;

import org.springframework.util.StringUtils;

/**
 * URLs públicas de las imágenes de contenido y de productos a partir de
 * {@code hoseg.imagenes.base-url} (el bucket de Supabase o /images del portal).
 */
public final class UrlImagen {

    private UrlImagen() {
    }

    /** "https://x/imagenes/" → "https://x/imagenes": sin barra final, para no generar "//". */
    public static String base(String base) {
        return base == null ? "" : StringUtils.trimTrailingCharacter(base.strip(), '/');
    }

    /**
     * Ruta guardada → URL para el navegador. Una ruta relativa ("productos/HSG-CAS-001.jpg")
     * se cuelga de la base; las URLs completas (http, https) y las rutas del propio portal
     * ("/images/...") se respetan tal cual. Vacía → null.
     *
     * @param base base ya normalizada con {@link #base(String)}
     */
    public static String resolver(String base, String ruta) {
        if (ruta == null || ruta.isBlank()) {
            return null;
        }
        String limpia = ruta.strip();
        if (limpia.startsWith("http://") || limpia.startsWith("https://") || limpia.startsWith("/")) {
            return limpia;
        }
        return base + "/" + limpia;
    }
}
