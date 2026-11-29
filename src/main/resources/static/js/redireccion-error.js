/* =====================================================================
   HÖSÉG Web · Páginas de error (error.html, error/404.html)
   Cuenta regresiva y vuelta al inicio. Antes era un <script> en línea en
   cada plantilla; la Content-Security-Policy (script-src 'self', SEG-07)
   no permite código en línea.
   Espera #hs-segundos (el número que baja) y #hs-link-inicio (el destino).
   ===================================================================== */
(function () {
    'use strict';

    var etiqueta = document.getElementById('hs-segundos');
    var enlace = document.getElementById('hs-link-inicio');
    if (!etiqueta || !enlace) {
        return;
    }

    var segundosRestantes = parseInt(etiqueta.textContent, 10) || 8;
    var intervalo = setInterval(function () {
        segundosRestantes -= 1;
        if (segundosRestantes <= 0) {
            clearInterval(intervalo);
            window.location.href = enlace.href;
            return;
        }
        etiqueta.textContent = segundosRestantes;
    }, 1000);
})();
