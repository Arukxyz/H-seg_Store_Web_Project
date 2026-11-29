package pe.edu.utp.hoseg.web.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiSecurityConfigTest {

    @Test
    void laClaveDelPersonalNoPuedeSerLaDelQr() {
        assertThatThrownBy(() -> ApiSecurityConfig.exigirClavesDistintas("la-misma-clave", "la-misma-clave"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET_PERSONAL");
    }

    @Test
    void conClavesDistintasArranca() {
        assertThatCode(() -> ApiSecurityConfig.exigirClavesDistintas("clave-del-personal", "clave-del-qr"))
                .doesNotThrowAnyException();
    }
}
