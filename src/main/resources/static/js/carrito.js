/* =====================================================================
   HÖSÉG Web · Carrito sin recargar (todo el sitio)
   Mejora progresiva: sin JavaScript los formularios funcionan igual,
   recargando. Con JavaScript:
   - "Agregar" de las tarjetas (fragments/product-card.html): talla única
     con un toque; con tallas, despliega el selector en la tarjeta.
   - "Agregar al carrito" del detalle: se queda en la ficha.
   - En /carrito, − / + y Quitar reemplazan solo el contenido del carrito
     (fragmento "contenido" que devuelve el servidor ya recalculado).
   - El contador del navbar y un aviso flotante confirman cada acción.
   El precio, el stock y los totales que valen son siempre los del servidor:
   cada petición lleva la cabecera X-Hoseg-Parcial y el servidor responde
   JSON (agregar) o el fragmento HTML (actualizar / quitar).
   ===================================================================== */
(() => {
    'use strict';

    if (!window.fetch) {
        return;
    }

    const CABECERA_PARCIAL = 'X-Hoseg-Parcial';
    const DURACION_AVISO_MS = 5000;
    const SALIDA_LINEA_MS = 220;   // igual que --hs-t-pill
    const MARCA_AGREGADO_MS = 1600;

    const meta = (nombre) => document.querySelector(`meta[name="${nombre}"]`)?.content ?? null;
    const rutaCarrito = meta('hs-ruta-carrito') || '/carrito';
    const menosMovimiento = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const esperar = (ms) => new Promise((resolver) => setTimeout(resolver, ms));

    const cabeceras = () => {
        const h = { [CABECERA_PARCIAL]: 'true' };
        const token = meta('_csrf');
        const nombre = meta('_csrf_header');
        if (token && nombre) h[nombre] = token;
        return h;
    };

    /* ---------- Contador del navbar ----------
       El badge solo existe si hay ítems; aquí se crea, cambia o quita. El
       último valor se guarda como lo hace navbar.js, para que al cambiar de
       página no vuelva a latir por la misma compra. */
    const actualizarContador = (unidades) => {
        document.querySelectorAll('.hs-carrito-icono').forEach((icono) => {
            let badge = icono.querySelector('.hs-carrito-icono__badge');
            const anteriores = badge ? parseInt(badge.textContent, 10) || 0 : 0;
            if (unidades <= 0) {
                badge?.remove();
                return;
            }
            if (!badge) {
                badge = document.createElement('span');
                badge.className = 'hs-carrito-icono__badge';
                icono.appendChild(badge);
            }
            badge.textContent = String(unidades);
            if (unidades > anteriores && !menosMovimiento()) {
                badge.classList.remove('is-latido');
                void badge.offsetWidth;   // reinicia la animación si ya latía
                badge.classList.add('is-latido');
            }
        });
        document.querySelectorAll('.hs-nav__carrito').forEach((enlace) => {
            enlace.setAttribute('aria-label', unidades > 0 ? `Carrito, ${unidades} ${unidades === 1 ? 'unidad' : 'unidades'}` : 'Carrito');
        });
        try {
            sessionStorage.setItem('hs-carrito-unidades', String(unidades));
        } catch (e) {
            // Sin sessionStorage solo se pierde el latido entre páginas.
        }
    };

    /* ---------- Aviso flotante ---------- */
    let aviso = null;
    let esperaAviso = null;

    const crearAviso = () => {
        aviso = document.createElement('div');
        aviso.className = 'hs-aviso-flotante';
        aviso.hidden = true;
        aviso.innerHTML = `
            <span class="hs-aviso-flotante__icono" aria-hidden="true"><i class="bi"></i></span>
            <span class="hs-aviso-flotante__texto" role="status" aria-live="polite"></span>
            <a class="hs-aviso-flotante__accion" href="">Ver carrito</a>
            <button class="hs-btn-icono hs-btn-icono--sm" type="button" aria-label="Cerrar aviso">
                <i class="bi bi-x-lg" aria-hidden="true"></i>
            </button>`;
        aviso.querySelector('.hs-aviso-flotante__accion').href = rutaCarrito;
        aviso.querySelector('button').addEventListener('click', ocultarAviso);
        // Mientras el cursor o el foco están en el aviso, no se va
        aviso.addEventListener('mouseenter', () => clearTimeout(esperaAviso));
        aviso.addEventListener('mouseleave', programarCierre);
        aviso.addEventListener('focusin', () => clearTimeout(esperaAviso));
        document.body.appendChild(aviso);
    };

    function programarCierre() {
        clearTimeout(esperaAviso);
        esperaAviso = setTimeout(ocultarAviso, DURACION_AVISO_MS);
    }

    function ocultarAviso() {
        if (!aviso) return;
        clearTimeout(esperaAviso);
        aviso.classList.remove('is-visible');
        setTimeout(() => { if (!aviso.classList.contains('is-visible')) aviso.hidden = true; }, 250);
    }

    const mostrarAviso = (mensaje, { error = false } = {}) => {
        if (!aviso) crearAviso();
        aviso.classList.toggle('hs-aviso-flotante--error', error);
        aviso.querySelector('.bi').className = 'bi ' + (error ? 'bi-exclamation-lg' : 'bi-check2');
        aviso.querySelector('.hs-aviso-flotante__accion').hidden = error;
        aviso.querySelector('.hs-aviso-flotante__texto').textContent = mensaje;
        aviso.hidden = false;
        requestAnimationFrame(() => aviso.classList.add('is-visible'));
        programarCierre();
    };

    /* ---------- Agregar (tarjetas y detalle) ---------- */
    const agregar = async (codigo, cantidad = 1) => {
        const cuerpo = new URLSearchParams({ codigo, cantidad: String(cantidad) });
        const respuesta = await fetch(rutaCarrito + '/agregar', {
            method: 'POST',
            headers: cabeceras(),
            body: cuerpo
        });
        const tipo = respuesta.headers.get('Content-Type') || '';
        if (!tipo.includes('application/json')) {
            throw new Error('Respuesta inesperada: ' + respuesta.status);
        }
        const datos = await respuesta.json();
        actualizarContador(datos.unidades);
        mostrarAviso(datos.mensaje, { error: !datos.ok });
        return datos.ok;
    };

    /* Selector de tallas de la tarjeta */
    const selectorDe = (tarjeta) => tarjeta?.querySelector('[data-selector-tallas]') ?? null;

    const cerrarSelector = (tarjeta, { devolverFoco = false } = {}) => {
        const selector = selectorDe(tarjeta);
        const boton = tarjeta?.querySelector('[data-abrir-tallas]');
        if (!selector || selector.hidden) return;
        selector.classList.remove('is-abierto');
        boton?.setAttribute('aria-expanded', 'false');
        setTimeout(() => { if (!selector.classList.contains('is-abierto')) selector.hidden = true; }, SALIDA_LINEA_MS);
        if (devolverFoco) boton?.focus();
    };

    const abrirSelector = (tarjeta) => {
        document.querySelectorAll('[data-selector-tallas].is-abierto').forEach((otro) => {
            cerrarSelector(otro.closest('.hs-card'));
        });
        const selector = selectorDe(tarjeta);
        if (!selector) return;
        selector.hidden = false;
        tarjeta.querySelector('[data-abrir-tallas]')?.setAttribute('aria-expanded', 'true');
        requestAnimationFrame(() => selector.classList.add('is-abierto'));
        selector.querySelector('button[data-agregar-codigo]:not(:disabled)')?.focus({ preventScroll: true });
    };

    const marcarAgregado = (tarjeta) => {
        const boton = tarjeta?.querySelector('.hs-card__agregar');
        const icono = boton?.querySelector('.bi');
        if (!boton || !icono) return;
        boton.classList.add('is-agregado');
        icono.className = 'bi bi-check2';
        setTimeout(() => {
            boton.classList.remove('is-agregado');
            icono.className = 'bi bi-bag-plus';
        }, MARCA_AGREGADO_MS);
    };

    /** Muestra los botones "Agregar" (nacen ocultos para quien no tiene JavaScript). */
    const activar = (contenedor = document) => {
        contenedor.querySelectorAll('.hs-card__agregar[hidden]').forEach((b) => { b.hidden = false; });
    };

    document.addEventListener('click', async (e) => {
        // El carrusel de la Home cancela el clic en tarjetas laterales (primero las centra)
        if (e.defaultPrevented) return;

        const abrir = e.target.closest('[data-abrir-tallas]');
        if (abrir) {
            const tarjeta = abrir.closest('.hs-card');
            if (abrir.getAttribute('aria-expanded') === 'true') {
                cerrarSelector(tarjeta);
            } else {
                abrirSelector(tarjeta);
            }
            return;
        }

        const cerrar = e.target.closest('[data-cerrar-tallas]');
        if (cerrar) {
            cerrarSelector(cerrar.closest('.hs-card'), { devolverFoco: true });
            return;
        }

        const boton = e.target.closest('.hs-card [data-agregar-codigo]');
        if (boton) {
            if (boton.classList.contains('is-cargando')) return;
            const tarjeta = boton.closest('.hs-card');
            boton.classList.add('is-cargando');
            boton.setAttribute('aria-busy', 'true');
            try {
                if (await agregar(boton.dataset.agregarCodigo)) {
                    cerrarSelector(tarjeta);
                    marcarAgregado(tarjeta);
                }
            } catch (error) {
                mostrarAviso('No pudimos agregar el producto. Inténtalo otra vez.', { error: true });
            } finally {
                boton.classList.remove('is-cargando');
                boton.removeAttribute('aria-busy');
            }
            return;
        }

        // Clic fuera de un selector abierto: se cierra
        document.querySelectorAll('[data-selector-tallas].is-abierto').forEach((selector) => {
            if (!selector.contains(e.target)) cerrarSelector(selector.closest('.hs-card'));
        });
    });

    document.addEventListener('keydown', (e) => {
        if (e.key !== 'Escape') return;
        const abierto = document.querySelector('[data-selector-tallas].is-abierto');
        if (abierto) cerrarSelector(abierto.closest('.hs-card'), { devolverFoco: true });
    });

    /* Formulario del detalle: se queda en la ficha */
    document.querySelectorAll('form[data-agregar-form]').forEach((form) => {
        form.addEventListener('submit', async (e) => {
            if (!form.checkValidity()) return;   // el navegador muestra qué falta (talla)
            e.preventDefault();
            const boton = e.submitter || form.querySelector('[type=submit]');
            const datos = new FormData(form);
            if (boton) boton.disabled = true;
            try {
                await agregar(datos.get('codigo'), datos.get('cantidad') || 1);
            } catch (error) {
                form.submit();   // si algo falla, el envío normal (recarga con el aviso)
            } finally {
                if (boton) boton.disabled = false;
            }
        });
    });

    /* ---------- /carrito: − / + y Quitar sin recargar ---------- */
    const pagina = document.querySelector('main');
    const anuncio = document.querySelector('[data-carrito-anuncio]');

    const reemplazarCarrito = async (form, submitter) => {
        const actual = document.querySelector('[data-carrito]');
        const datos = new URLSearchParams(new FormData(form));
        if (submitter?.name) datos.set(submitter.name, submitter.value);

        const codigo = datos.get('codigo');
        const quita = form.action.endsWith('/quitar') || parseInt(datos.get('cantidad'), 10) <= 0;
        const linea = actual.querySelector(`[data-linea="${CSS.escape(codigo)}"]`);
        const etiquetaFoco = submitter?.getAttribute('aria-label');
        linea?.classList.add(quita ? 'is-saliendo' : 'is-actualizando');

        const respuesta = await fetch(form.action, { method: 'POST', headers: cabeceras(), body: datos });
        if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
        const plantilla = document.createElement('template');
        plantilla.innerHTML = (await respuesta.text()).trim();
        const nuevo = plantilla.content.querySelector('[data-carrito]');
        if (!nuevo) throw new Error('Respuesta sin carrito');

        // Lo que llega no vuelve a "entrar" con la cascada de la carga inicial
        nuevo.querySelectorAll('.hs-entrada').forEach((el) => el.classList.remove('hs-entrada'));
        if (quita && !menosMovimiento()) await esperar(SALIDA_LINEA_MS);

        actual.replaceWith(nuevo);
        const vacio = nuevo.dataset.vacio === 'true';
        pagina?.classList.toggle('hs-pagina--con-barra', !vacio);
        actualizarContador(parseInt(nuevo.dataset.unidades, 10) || 0);
        if (anuncio) {
            anuncio.textContent = quita ? 'Producto quitado del carrito.' : 'Cantidad actualizada.';
        }

        // El foco vuelve al mismo botón de la misma línea; si la línea ya no está, a la lista
        const lineaNueva = !quita && nuevo.querySelector(`[data-linea="${CSS.escape(codigo)}"]`);
        const destino = (lineaNueva && etiquetaFoco && lineaNueva.querySelector(`button[aria-label="${CSS.escape(etiquetaFoco)}"]`))
            || nuevo.querySelector('[data-carrito-lineas]')
            || nuevo.querySelector('a, button');
        destino?.focus({ preventScroll: true });
    };

    if (document.querySelector('[data-carrito]')) {
        document.addEventListener('submit', async (e) => {
            const form = e.target;
            if (!form.closest('[data-carrito]') || !/\/carrito\/(actualizar|quitar)$/.test(form.action)) return;
            e.preventDefault();
            try {
                await reemplazarCarrito(form, e.submitter);
            } catch (error) {
                window.location.href = rutaCarrito;   // si algo falla, la página completa
            }
        });
    }

    activar();
    window.hsCarrito = { activar, actualizarContador, mostrarAviso };
})();
