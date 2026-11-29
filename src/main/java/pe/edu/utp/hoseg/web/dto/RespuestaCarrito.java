package pe.edu.utp.hoseg.web.dto;

/**
 * Respuesta de "Agregar al carrito" sin recargar (carrito.js): el mensaje para el aviso
 * y las unidades para el contador del navbar.
 *
 * @param ok       false si el producto ya no se vende o está agotado
 * @param mensaje  texto para el aviso flotante
 * @param unidades unidades en el carrito después de la operación
 */
public record RespuestaCarrito(boolean ok, String mensaje, int unidades) {
}
