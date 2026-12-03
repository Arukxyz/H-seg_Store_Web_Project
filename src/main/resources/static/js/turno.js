/*
 * Turno del personal (layout/admin.html): cuenta regresiva del JWT de la cookie
 * HOSEG_TURNO y botón para copiar el token.
 *
 * El reloj es solo informativo: quien cierra la sesión es el servidor
 * (TurnoJwtFilter). Al llegar a cero la página se recarga y el servidor, al ver
 * el token vencido, redirige al login con el aviso de turno terminado.
 */
(() => {
    const boton = document.querySelector('[data-turno-restante]');
    if (!boton) {
        return;
    }

    // Se cuenta desde lo que dijo el servidor, no desde el reloj del equipo
    const fin = Date.now() + Number(boton.dataset.turnoRestante) * 1000;
    const total = Number(boton.dataset.turnoTotal) || 0;
    // Aviso a los 5 minutos, o al último cuarto si el turno es corto (perfil demo)
    const umbral = Math.min(300, total / 4) * 1000;
    const relojes = document.querySelectorAll('[data-turno-reloj]');
    const aviso = document.querySelector('[data-turno-aviso]');
    let avisado = false;
    let intervalo;

    const dosDigitos = (n) => String(n).padStart(2, '0');
    const formato = (ms) => {
        const s = Math.max(0, Math.ceil(ms / 1000));
        return `${Math.floor(s / 3600)}:${dosDigitos(Math.floor(s / 60) % 60)}:${dosDigitos(s % 60)}`;
    };

    const tic = () => {
        const resta = fin - Date.now();
        relojes.forEach((reloj) => { reloj.textContent = formato(resta); });

        if (!avisado && resta <= umbral) {
            avisado = true;
            boton.classList.add('hs-turno--por-vencer');
            aviso?.classList.remove('d-none');
        }
        if (resta <= 0) {
            clearInterval(intervalo);
            boton.classList.add('hs-turno--vencido');
            // Un instante de margen para que el servidor también lo vea vencido
            setTimeout(() => window.location.reload(), 1500);
        }
    };

    tic();
    intervalo = setInterval(tic, 1000);

    const copiar = document.querySelector('[data-turno-copiar]');
    const token = document.getElementById('turno-token');
    copiar?.addEventListener('click', async () => {
        try {
            await navigator.clipboard.writeText(token.value);
        } catch {
            token.select();
            document.execCommand('copy');
        }
        copiar.innerHTML = '<i class="bi bi-clipboard-check me-1" aria-hidden="true"></i>Copiado';
    });
})();
