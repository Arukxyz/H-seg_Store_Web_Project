package pe.edu.utp.hoseg.web.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.hoseg.web.dto.LineaLogisticaVista;
import pe.edu.utp.hoseg.web.dto.PedidoLogisticaVista;
import pe.edu.utp.hoseg.web.dto.ProductoEdicionForm;
import pe.edu.utp.hoseg.web.dto.ProductoNuevoForm;
import pe.edu.utp.hoseg.web.dto.ProveedorForm;
import pe.edu.utp.hoseg.web.model.Envio;
import pe.edu.utp.hoseg.web.model.EstadoEnvio;
import pe.edu.utp.hoseg.web.model.EstadoPedidoProveedor;
import pe.edu.utp.hoseg.web.model.EstadoVenta;
import pe.edu.utp.hoseg.web.model.PedidoProveedor;
import pe.edu.utp.hoseg.web.model.Producto;
import pe.edu.utp.hoseg.web.model.Proveedor;
import pe.edu.utp.hoseg.web.model.TipoEnvio;
import pe.edu.utp.hoseg.web.repository.CategoriaRepository;
import pe.edu.utp.hoseg.web.repository.ColeccionRepository;
import pe.edu.utp.hoseg.web.repository.EnvioRepository;
import pe.edu.utp.hoseg.web.repository.PedidoProveedorRepository;
import pe.edu.utp.hoseg.web.repository.ProductoRepository;
import pe.edu.utp.hoseg.web.repository.ProveedorRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class LogisticaService {

    private final EnvioRepository envioRepository;
    private final ProductoRepository productoRepository;
    private final ProveedorRepository proveedorRepository;
    private final PedidoProveedorRepository pedidoProveedorRepository;
    private final CategoriaRepository categoriaRepository;
    private final ColeccionRepository coleccionRepository;

    public LogisticaService(EnvioRepository envioRepository,
                            ProductoRepository productoRepository,
                            ProveedorRepository proveedorRepository,
                            PedidoProveedorRepository pedidoProveedorRepository,
                            CategoriaRepository categoriaRepository,
                            ColeccionRepository coleccionRepository) {
        this.envioRepository = envioRepository;
        this.productoRepository = productoRepository;
        this.proveedorRepository = proveedorRepository;
        this.pedidoProveedorRepository = pedidoProveedorRepository;
        this.categoriaRepository = categoriaRepository;
        this.coleccionRepository = coleccionRepository;
    }

    // ---------- 1. Despachos de pedidos web ----------

    public List<PedidoLogisticaVista> pedidosPagadosPorTipo(TipoEnvio tipo) {
        return envioRepository.findByVentaEstadoOrderByCreadoEnDesc(EstadoVenta.PAGADO).stream()
                .filter(e -> e.getTipo() == tipo)
                .map(LogisticaService::aVista)
                .toList();
    }

    @Transactional
    public void avanzarEstado(Integer idEnvio, EstadoEnvio nuevoEstado, String courier, String codigoSeguimiento) {
        Envio envio = envioRepository.findById(idEnvio)
                .orElseThrow(() -> new RecursoNoEncontradoException("Envío no encontrado: " + idEnvio));

        if (envio.getVenta().getEstado() != EstadoVenta.PAGADO) {
            throw new NegocioException("Solo se pueden atender pedidos con pago confirmado.");
        }

        EstadoEnvio actual = envio.getEstado();
        boolean esDelivery = envio.getTipo() == TipoEnvio.DELIVERY;

        if (nuevoEstado == EstadoEnvio.EN_CAMINO) {
            if (!esDelivery || actual != EstadoEnvio.PREPARANDO) {
                throw new NegocioException("Transición no permitida hacia En Camino.");
            }
            envio.setEstado(EstadoEnvio.EN_CAMINO);
            envio.setCourier(limpio(courier) != null ? limpio(courier) : "HÖSÉG Express");
            envio.setCodigoSeguimiento(limpio(codigoSeguimiento));
            envio.setFechaDespacho(OffsetDateTime.now());
        } else if (nuevoEstado == EstadoEnvio.ENTREGADO) {
            boolean valido = (esDelivery && actual == EstadoEnvio.EN_CAMINO)
                    || (!esDelivery && actual == EstadoEnvio.PREPARANDO);
            if (!valido) {
                throw new NegocioException("Transición no permitida hacia Entregado.");
            }
            envio.setEstado(EstadoEnvio.ENTREGADO);
            envio.setFechaEntrega(OffsetDateTime.now());
        } else {
            throw new NegocioException("Estado de destino no válido para logística.");
        }

        envioRepository.save(envio);
    }

    // ---------- 2. Inventario y stock crítico ----------

    public List<Producto> inventarioActivo() {
        return productoRepository.findByActivoTrueOrderByNombreAscCodigoAsc();
    }

    @Transactional
    public void reponerStock(String codigoProducto, int cantidad) {
        if (cantidad <= 0) {
            throw new NegocioException("La cantidad a ingresar debe ser mayor a cero.");
        }
        int filas = productoRepository.sumarStockComercial(codigoProducto, cantidad);
        if (filas == 0) {
            throw new RecursoNoEncontradoException("Producto no encontrado: " + codigoProducto);
        }
    }

    /**
     * Alta de una variante desde el modal "Nuevo producto". El formato de cada campo
     * ya lo validó el DTO (@Valid); aquí van las reglas que dependen de la base:
     * código único y categoría/colección existentes.
     */
    @Transactional
    public void crearProducto(ProductoNuevoForm form) {
        String codigo = form.getCodigo().trim().toUpperCase();
        if (productoRepository.existsById(codigo)) {
            throw new NegocioException("Ya existe un producto con el código " + codigo + ".");
        }
        Producto p = new Producto();
        p.setCodigo(codigo);
        p.setNombre(form.getNombre().trim());
        p.setMarca("HÖSÉG");
        p.setCategoria(categoriaExistente(form.getCategoria()));
        p.setColeccion(coleccionExistente(form.getColeccion()));
        p.setTalla(limpio(form.getTalla()));
        p.setPrecio(form.getPrecio());
        p.setStockComercial(form.getStockInicial());
        p.setStockComprometido(0);
        p.setStockMinimo(form.getStockMinimo());
        p.setTipoCompromiso(form.getTipoCompromiso());
        p.setVisibleWeb(true);
        p.setActivo(true);
        p.setDestacado(false);
        productoRepository.save(p);
    }

    /**
     * Edita los datos comerciales de una variante. No toca el código (clave referenciada por
     * ventas, donaciones y movimientos) ni el stock (eso es "reponer" u órdenes a talleres).
     * {@code aplica_triple_impacto} se recalcula sola en la base a partir del compromiso.
     */
    @Transactional
    public void editarProducto(String codigo, ProductoEdicionForm form) {
        Producto p = productoRepository.findById(codigo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado: " + codigo));

        String categoria = categoriaExistente(form.getCategoria());
        String coleccion = coleccionExistente(form.getColeccion());

        p.setNombre(form.getNombre().trim());
        p.setCategoria(categoria);
        p.setColeccion(coleccion);
        p.setTalla(limpio(form.getTalla()));
        p.setPrecio(form.getPrecio());
        p.setStockMinimo(form.getStockMinimo());
        p.setTipoCompromiso(form.getTipoCompromiso());
    }

    // categoria y coleccion son claves foráneas por nombre (tablas categoria y coleccion, 07)
    private String categoriaExistente(String nombre) {
        String categoria = nombre.trim();
        if (!categoriaRepository.existsById(categoria)) {
            throw new NegocioException("La categoría «" + categoria + "» no existe.");
        }
        return categoria;
    }

    private String coleccionExistente(String nombre) {
        String coleccion = limpio(nombre);
        if (coleccion != null && !coleccionRepository.existsById(coleccion)) {
            throw new NegocioException("La colección «" + coleccion + "» no existe.");
        }
        return coleccion;
    }

    // ---------- 3. Proveedores y órdenes a talleres ----------

    public List<Proveedor> proveedoresActivos() {
        return proveedorRepository.findByActivoTrueOrderByNombreTallerAsc();
    }

    public List<PedidoProveedor> pedidosProveedores() {
        return pedidoProveedorRepository.todosConDetalle();
    }

    /** Cuántas órdenes tiene cada taller (id → cantidad), a partir de las ya cargadas. */
    public static Map<Integer, Long> ordenesPorProveedor(List<PedidoProveedor> ordenes) {
        return ordenes.stream()
                .collect(Collectors.groupingBy(o -> o.getProveedor().getId(), Collectors.counting()));
    }

    /** El formato (nombre obligatorio, RUC de 11 dígitos, teléfono) lo valida ProveedorForm. */
    @Transactional
    public void registrarProveedor(ProveedorForm form) {
        Proveedor p = new Proveedor();
        p.setNombreTaller(form.getNombreTaller().trim());
        p.setRuc(limpio(form.getRuc()));
        p.setContacto(limpio(form.getContacto()));
        p.setTelefono(limpio(form.getTelefono()));
        p.setActivo(true);
        proveedorRepository.save(p);
    }

    /**
     * Borrado físico de un taller, solo si nunca recibió órdenes: pedido_proveedor
     * lo referencia y esas órdenes son el historial de lo que ingresó al inventario.
     * Devuelve el nombre del taller eliminado para el aviso.
     */
    @Transactional
    public String eliminarProveedor(Integer id) {
        Proveedor proveedor = proveedorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Proveedor no encontrado: " + id));
        long ordenes = pedidoProveedorRepository.countByProveedorId(id);
        if (ordenes > 0) {
            throw new NegocioException("No se puede eliminar «" + proveedor.getNombreTaller() + "»: tiene "
                    + ordenes + (ordenes == 1 ? " orden registrada" : " órdenes registradas")
                    + " y se perdería el historial de lo que ingresó al inventario.");
        }
        proveedorRepository.delete(proveedor);
        return proveedor.getNombreTaller();
    }

    @Transactional
    public void crearOrdenProveedor(Integer idProveedor, String codigoProducto, String descripcion, int cantidad, Integer idUsuario) {
        if (cantidad <= 0) {
            throw new NegocioException("La cantidad solicitada debe ser mayor a cero.");
        }
        Proveedor proveedor = proveedorRepository.findById(idProveedor)
                .orElseThrow(() -> new RecursoNoEncontradoException("Proveedor no encontrado: " + idProveedor));

        Producto producto = null;
        if (codigoProducto != null && !codigoProducto.isBlank()) {
            producto = productoRepository.findById(codigoProducto.trim())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado: " + codigoProducto));
        }

        PedidoProveedor orden = new PedidoProveedor();
        orden.setProveedor(proveedor);
        orden.setProducto(producto);
        orden.setDescripcion(limpio(descripcion));
        orden.setCantidad(cantidad);
        orden.setEstado(EstadoPedidoProveedor.SOLICITADO);
        orden.setIdUsuario(idUsuario);
        pedidoProveedorRepository.save(orden);
    }

        @Transactional
    public void recibirOrdenProveedor(Integer idOrden) {
        PedidoProveedor orden = pedidoProveedorRepository.findById(idOrden)
                .orElseThrow(() -> new RecursoNoEncontradoException("Orden no encontrada: " + idOrden));
        if (orden.getEstado() != EstadoPedidoProveedor.SOLICITADO
                && orden.getEstado() != EstadoPedidoProveedor.EN_PROCESO) {
            throw new NegocioException("Solo se pueden recibir órdenes en estado Solicitado.");
        }
        orden.setEstado(EstadoPedidoProveedor.RECIBIDO);
        pedidoProveedorRepository.save(orden);

        if (orden.getProducto() != null) {
            productoRepository.sumarStockComercial(orden.getProducto().getCodigo(), orden.getCantidad());
        }
    }


    private static PedidoLogisticaVista aVista(Envio e) {
        List<LineaLogisticaVista> lineas = e.getVenta().getDetalles().stream()
                .map(d -> new LineaLogisticaVista(
                        d.getProducto().getCodigo(),
                        d.getProducto().getNombre(),
                        d.getProducto().getTallaMostrada(),
                        d.getCantidad()))
                .toList();

        String destino = e.getTipo() == TipoEnvio.DELIVERY
                ? String.join(", ",
                    java.util.stream.Stream.of(e.getDireccion(), e.getDistrito(), e.getProvincia())
                            .filter(s -> s != null && !s.isBlank()).toList())
                : "Recojo en tienda HÖSÉG";

        return new PedidoLogisticaVista(
                e.getId(),
                e.getVenta().getId(),
                e.getVenta().getCodigoComprobante(),
                e.getVenta().getFecha(),
                e.getTipo(),
                e.getEstado(),
                e.getNombreReceptor(),
                e.getTelefonoReceptor(),
                destino,
                e.getCourier(),
                e.getCodigoSeguimiento(),
                lineas
        );
    }

    private static String limpio(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }
}
