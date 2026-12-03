package pe.edu.utp.hoseg.web.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pe.edu.utp.hoseg.web.dto.ProductoNuevoForm;
import pe.edu.utp.hoseg.web.dto.ProveedorForm;
import pe.edu.utp.hoseg.web.model.PedidoProveedor;
import pe.edu.utp.hoseg.web.model.Producto;
import pe.edu.utp.hoseg.web.model.Proveedor;
import pe.edu.utp.hoseg.web.model.TipoCompromiso;
import pe.edu.utp.hoseg.web.repository.CategoriaRepository;
import pe.edu.utp.hoseg.web.repository.ColeccionRepository;
import pe.edu.utp.hoseg.web.repository.EnvioRepository;
import pe.edu.utp.hoseg.web.repository.PedidoProveedorRepository;
import pe.edu.utp.hoseg.web.repository.ProductoRepository;
import pe.edu.utp.hoseg.web.repository.ProveedorRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LogisticaServiceTest {

    @Mock private EnvioRepository envioRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private ProveedorRepository proveedorRepository;
    @Mock private PedidoProveedorRepository pedidoProveedorRepository;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private ColeccionRepository coleccionRepository;

    @InjectMocks
    private LogisticaService logisticaService;

    // ---------- Eliminar taller ----------

    @Test
    void unTallerSinOrdenesSeEliminaDeVerdad() {
        Proveedor taller = taller(3, "Taller Textil Andino");
        when(proveedorRepository.findById(3)).thenReturn(Optional.of(taller));
        when(pedidoProveedorRepository.countByProveedorId(3)).thenReturn(0L);

        assertThat(logisticaService.eliminarProveedor(3)).isEqualTo("Taller Textil Andino");
        verify(proveedorRepository).delete(taller);
    }

    @Test
    void unTallerConOrdenesNoSeEliminaParaNoPerderElHistorial() {
        when(proveedorRepository.findById(3)).thenReturn(Optional.of(taller(3, "Taller Textil Andino")));
        when(pedidoProveedorRepository.countByProveedorId(3)).thenReturn(2L);

        assertThatThrownBy(() -> logisticaService.eliminarProveedor(3))
                .isInstanceOf(NegocioException.class)
                .hasMessageContaining("2 órdenes registradas");
        verify(proveedorRepository, never()).delete(any());
    }

    @Test
    void eliminarUnTallerInexistenteDa404() {
        when(proveedorRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> logisticaService.eliminarProveedor(99))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void cuentaLasOrdenesDeCadaTaller() {
        Proveedor a = taller(1, "A");
        Proveedor b = taller(2, "B");
        assertThat(LogisticaService.ordenesPorProveedor(List.of(orden(a), orden(a), orden(b))))
                .isEqualTo(Map.of(1, 2L, 2, 1L));
    }

    // ---------- Registrar taller y producto con DTO ----------

    @Test
    void registrarTallerGuardaLosCamposLimpios() {
        ProveedorForm form = new ProveedorForm();
        form.setNombreTaller("  Taller Textil Andino ");
        form.setRuc("20503644968");
        form.setContacto(" ");
        form.setTelefono("987 654 321");

        logisticaService.registrarProveedor(form);

        ArgumentCaptor<Proveedor> guardado = ArgumentCaptor.forClass(Proveedor.class);
        verify(proveedorRepository).save(guardado.capture());
        assertThat(guardado.getValue().getNombreTaller()).isEqualTo("Taller Textil Andino");
        assertThat(guardado.getValue().getRuc()).isEqualTo("20503644968");
        assertThat(guardado.getValue().getContacto()).isNull();
        assertThat(guardado.getValue().isActivo()).isTrue();
    }

    @Test
    void crearProductoRechazaUnCodigoRepetido() {
        when(productoRepository.existsById("HSG-CAS-001")).thenReturn(true);

        assertThatThrownBy(() -> logisticaService.crearProducto(nuevo("hsg-cas-001", "Casacas")))
                .isInstanceOf(NegocioException.class)
                .hasMessageContaining("HSG-CAS-001");
        verify(productoRepository, never()).save(any());
    }

    @Test
    void crearProductoRechazaUnaCategoriaQueNoExiste() {
        when(productoRepository.existsById("HSG-CAS-010")).thenReturn(false);
        when(categoriaRepository.existsById("Inventada")).thenReturn(false);

        assertThatThrownBy(() -> logisticaService.crearProducto(nuevo("HSG-CAS-010", "Inventada")))
                .isInstanceOf(NegocioException.class)
                .hasMessageContaining("Inventada");
        verify(productoRepository, never()).save(any());
    }

    @Test
    void crearProductoGuardaLaVarianteConSuStockInicial() {
        when(productoRepository.existsById("HSG-CAS-010")).thenReturn(false);
        when(categoriaRepository.existsById("Casacas")).thenReturn(true);

        logisticaService.crearProducto(nuevo("hsg-cas-010", "Casacas"));

        ArgumentCaptor<Producto> guardado = ArgumentCaptor.forClass(Producto.class);
        verify(productoRepository).save(guardado.capture());
        Producto p = guardado.getValue();
        assertThat(p.getCodigo()).isEqualTo("HSG-CAS-010");
        assertThat(p.getStockComercial()).isEqualTo(12);
        assertThat(p.getStockComprometido()).isZero();
        assertThat(p.getStockMinimo()).isEqualTo(3);
        assertThat(p.getTipoCompromiso()).isEqualTo(TipoCompromiso.ABRIGO);
    }

    private static Proveedor taller(int id, String nombre) {
        Proveedor p = new Proveedor();
        ReflectionTestUtils.setField(p, "id", id);
        p.setNombreTaller(nombre);
        return p;
    }

    private static PedidoProveedor orden(Proveedor taller) {
        PedidoProveedor o = new PedidoProveedor();
        o.setProveedor(taller);
        return o;
    }

    private static ProductoNuevoForm nuevo(String codigo, String categoria) {
        ProductoNuevoForm form = new ProductoNuevoForm();
        form.setCodigo(codigo);
        form.setNombre("Casaca Andina");
        form.setCategoria(categoria);
        form.setTalla("M");
        form.setPrecio(new BigDecimal("259.90"));
        form.setStockInicial(12);
        form.setTipoCompromiso(TipoCompromiso.ABRIGO);
        return form;
    }
}
