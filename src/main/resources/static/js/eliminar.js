/*
 * Modal de confirmación de borrado (layout/admin.html, #modal-eliminar).
 *
 * El botón que lo abre trae a dónde enviar el POST y qué se va a borrar:
 *   data-bs-toggle="modal" data-bs-target="#modal-eliminar"
 *   data-eliminar-url="/admin/cafe/carta/5/eliminar"
 *   data-eliminar-nombre="Americano"
 *   data-eliminar-detalle="(opcional) aviso extra"
 *
 * "Eliminar" sigue deshabilitado hasta que se sabe la ruta: sin JavaScript no se
 * envía nada a ciegas. Las reglas de negocio (p. ej. un taller con órdenes no se
 * borra) las aplica el servidor de todos modos.
 */
(() => {
    const modal = document.getElementById('modal-eliminar');
    if (!modal) {
        return;
    }
    const form = modal.querySelector('[data-eliminar-form]');
    const nombre = modal.querySelector('[data-eliminar-nombre]');
    const detalle = modal.querySelector('[data-eliminar-detalle]');
    const enviar = form.querySelector('[type="submit"]');

    modal.addEventListener('show.bs.modal', (evento) => {
        const origen = evento.relatedTarget;
        if (!origen || !origen.dataset.eliminarUrl) {
            enviar.disabled = true;
            return;
        }
        form.action = origen.dataset.eliminarUrl;
        nombre.textContent = origen.dataset.eliminarNombre || 'este registro';
        detalle.textContent = origen.dataset.eliminarDetalle || '';
        detalle.hidden = !origen.dataset.eliminarDetalle;
        enviar.disabled = false;
    });

    modal.addEventListener('hidden.bs.modal', () => {
        enviar.disabled = true;
    });
})();
