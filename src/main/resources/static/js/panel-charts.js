/* =====================================================================
   HÖSÉG Web · Panel del administrador en vivo (admin/panel.html)
   - Dibuja los tres gráficos con las series que calcula el servidor
     (GraficosPanel, JSON en #datos-graficos).
   - Cada data-intervalo ms vuelve a pedir data-url-datos
     (GET /admin/panel/datos, mismo rango de fechas) y actualiza:
       · gráficos: chart.update(), Chart.js anima el cambio;
       · tarjetas [data-kpi]: la cifra cuenta hasta el valor nuevo y la
         tarjeta destaca un momento; [data-kpi-alerta] se pinta en alerta.
     Así una compra web o una confirmación del escritorio aparecen sin
     recargar la página. Las confirmaciones las escribe el escritorio en la
     base, por eso se consulta (no hay aviso del servidor).
   - Con la pestaña oculta no consulta; al volver, actualiza al momento.
   - Con "reducir movimiento" los cambios se aplican sin animación.
   ===================================================================== */
document.addEventListener('DOMContentLoaded', () => {
    'use strict';

    const panel = document.querySelector('[data-panel-vivo]');
    const canvasEstados = document.getElementById('chartEstadosPedidos');
    const canvasVentas = document.getElementById('chartVentasFecha');
    const canvasEnvios = document.getElementById('chartOperacionEnvios');
    const fuente = document.getElementById('datos-graficos');
    if (!panel || !canvasEstados || !canvasVentas || !canvasEnvios || !fuente || typeof Chart === 'undefined') return;

    const menosMovimiento = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const formatoSoles = new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    const soles = (monto) => 'S/ ' + formatoSoles.format(monto);

    const estilos = getComputedStyle(document.documentElement);
    const color = (variable) => estilos.getPropertyValue(variable).trim();
    const cTerracotta = color('--hs-terracotta');
    const cSage = color('--hs-sage');
    const cAmber = color('--hs-amber');
    const cBark = color('--hs-bark');
    const cMuted = color('--hs-muted');
    const cTarjeta = color('--hs-card');

    if (menosMovimiento) {
        Chart.defaults.animation = false;
    }

    /* ---------- Series → datos de cada gráfico ---------- */
    const serieEstados = (g) => [g.pagados, g.pendientes, g.anulados];
    const serieEnvios = (g) => [g.delivery, g.recojo, g.entregados, g.enProceso];
    const etiquetasVentas = (g) => (g.fechas.length ? g.fechas : ['Sin ventas pagadas']);
    const serieVentas = (g) => (g.ventas.length ? g.ventas.map(Number) : [0]);

    let graficos;
    try {
        graficos = JSON.parse(fuente.textContent);
    } catch (e) {
        return;
    }

    // Gráfico 1: CFO & CRO · Estado de pedidos (dona)
    const chartEstados = new Chart(canvasEstados, {
        type: 'doughnut',
        data: {
            labels: ['Pagados', 'Pendientes', 'Anulados'],
            datasets: [{
                data: serieEstados(graficos),
                backgroundColor: [cSage, cAmber, cMuted],
                borderWidth: 2,
                borderColor: cTarjeta
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { position: 'bottom' } }
        }
    });

    // Gráfico 2: CEO & CRO · Ventas pagadas por fecha (barras, hasta 7 días con ventas)
    const chartVentas = new Chart(canvasVentas, {
        type: 'bar',
        data: {
            labels: etiquetasVentas(graficos),
            datasets: [{
                label: 'Ventas pagadas (S/)',
                data: serieVentas(graficos),
                backgroundColor: cTerracotta,
                borderRadius: 8,
                maxBarThickness: 45   // evita barras anchas cuando hay 1 o 2 días
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: { y: { beginAtZero: true } }
        }
    });

    // Gráfico 3: COO · Logística y cumplimiento de entregas (barras horizontales)
    const chartEnvios = new Chart(canvasEnvios, {
        type: 'bar',
        data: {
            labels: ['Delivery', 'Recojo tienda', 'Entregados', 'En proceso'],
            datasets: [{
                label: 'Pedidos',
                data: serieEnvios(graficos),
                backgroundColor: [cBark, cTerracotta, cSage, cAmber],
                borderRadius: 8
            }]
        },
        options: {
            indexAxis: 'y',
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: { x: { beginAtZero: true, ticks: { precision: 0 } } }
        }
    });

    /* ---------- Actualización en vivo ---------- */
    const url = panel.dataset.urlDatos;
    const intervalo = Math.max(parseInt(panel.dataset.intervalo, 10) || 15000, 5000);
    const estado = panel.querySelector('[data-panel-estado]');
    const hora = panel.querySelector('[data-panel-hora]');
    const formatoHora = new Intl.DateTimeFormat('es-PE', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
    const DURACION_CONTEO_MS = 700;

    const igual = (a, b) => JSON.stringify(a) === JSON.stringify(b);

    /** Lleva la cifra de su valor actual al nuevo (conteo con frenado suave). */
    const contar = (el, nuevo) => {
        const esSoles = el.dataset.formato === 'soles';
        const anterior = parseFloat(el.dataset.valor ?? el.textContent.replace(/[^\d.-]/g, '')) || 0;
        el.dataset.valor = String(nuevo);
        const pintar = (v) => { el.textContent = esSoles ? soles(v) : String(Math.round(v)); };
        if (menosMovimiento || anterior === nuevo) {
            pintar(nuevo);
            return;
        }
        const inicio = performance.now();
        const paso = (ahora) => {
            const t = Math.min(1, (ahora - inicio) / DURACION_CONTEO_MS);
            pintar(anterior + (nuevo - anterior) * (1 - Math.pow(1 - t, 3)));
            if (t < 1) requestAnimationFrame(paso);
        };
        requestAnimationFrame(paso);
    };

    /** La cifra que cambió destaca un momento (.is-actualizado en su tarjeta KPI o en ella; admin.css). */
    const destacar = (el) => {
        if (menosMovimiento) return;
        const objetivo = el.closest('.hs-metric') ?? el;
        objetivo.classList.remove('is-actualizado');
        void objetivo.offsetWidth;   // reinicia la animación
        objetivo.classList.add('is-actualizado');
    };

    const valorActual = (el) => (el.dataset.formato === 'texto'
        ? el.textContent.trim()
        : parseFloat(el.dataset.valor ?? el.textContent.replace(/[^\d.-]/g, '')) || 0);

    const actualizarKpis = (datos) => {
        panel.querySelectorAll('[data-kpi]').forEach((el) => {
            const nuevo = datos[el.dataset.kpi];
            if (nuevo === undefined || nuevo === null) return;
            if (el.dataset.formato === 'texto') {
                if (valorActual(el) !== nuevo) {
                    el.textContent = nuevo;
                    destacar(el);
                }
                return;
            }
            const numero = Number(nuevo);
            if (valorActual(el) !== numero) {
                contar(el, numero);
                destacar(el);
            }
        });
        panel.querySelectorAll('[data-kpi-alerta]').forEach((tarjeta) => {
            tarjeta.classList.toggle('hs-metric--alerta', Number(datos[tarjeta.dataset.kpiAlerta]) > 0);
        });

        const ticket = document.getElementById('kpi-ticket-promedio');
        const nuevoTicket = Number(datos.graficos.ticketPromedio);
        if (ticket && valorActual(ticket) !== nuevoTicket) {
            contar(ticket, nuevoTicket);
            destacar(ticket);
        }
    };

    const actualizarGraficos = (g) => {
        if (!igual(serieEstados(g), serieEstados(graficos))) {
            chartEstados.data.datasets[0].data = serieEstados(g);
            chartEstados.update();
        }
        if (!igual(etiquetasVentas(g), etiquetasVentas(graficos)) || !igual(serieVentas(g), serieVentas(graficos))) {
            chartVentas.data.labels = etiquetasVentas(g);
            chartVentas.data.datasets[0].data = serieVentas(g);
            chartVentas.update();
        }
        if (!igual(serieEnvios(g), serieEnvios(graficos))) {
            chartEnvios.data.datasets[0].data = serieEnvios(g);
            chartEnvios.update();
        }
        graficos = g;
    };

    let espera = null;
    let consultando = false;
    let detenido = false;

    const programar = () => {
        clearTimeout(espera);
        if (!detenido && !document.hidden) espera = setTimeout(consultar, intervalo);
    };

    async function consultar() {
        if (consultando || detenido) return;
        consultando = true;
        try {
            const respuesta = await fetch(url, { headers: { Accept: 'application/json' }, cache: 'no-store' });
            const tipo = respuesta.headers.get('Content-Type') || '';
            // Sesión vencida: Spring Security redirige al login (HTML). Se deja de consultar.
            if (respuesta.redirected || !tipo.includes('application/json')) {
                detenido = true;
                if (hora) hora.textContent = 'pausado: vuelve a iniciar sesión';
                estado?.classList.add('is-pausado');
                return;
            }
            if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
            const datos = await respuesta.json();
            actualizarKpis(datos);
            actualizarGraficos(datos.graficos);
            if (hora) hora.textContent = 'actualizado ' + formatoHora.format(new Date());
            estado?.classList.remove('is-pausado');
        } catch (error) {
            // Sin red o error del servidor: se reintenta en el siguiente ciclo
            if (hora) hora.textContent = 'sin conexión, reintentando…';
            estado?.classList.add('is-pausado');
        } finally {
            consultando = false;
            programar();
        }
    }

    if (url) {
        if (estado) {
            estado.hidden = false;
            if (hora) hora.textContent = 'actualizado ' + formatoHora.format(new Date());
        }
        document.addEventListener('visibilitychange', () => {
            if (document.hidden) {
                clearTimeout(espera);
            } else {
                consultar();
            }
        });
        programar();
    }
});
