/* =====================================================================
   HÖSÉG Web · Lo que tiene que pasar antes de pintar la página
   Se carga en el <head> de layout/base.html SIN defer: corre antes de que
   el navegador dibuje el <body>. Antes era un <script> en línea; la
   Content-Security-Policy (script-src 'self', SEG-07) no permite código en
   línea, así que vive aquí.

   1. Aparición al entrar en pantalla (revelar.js): activa la clase
      .hs-revelar en <html> solo si el navegador puede hacerla y no se pidió
      menos movimiento. Sin JS todo queda visible.
   2. Imágenes opcionales (sustituye los onerror="" en línea): una <img> con
      data-si-falla="ocultar" se oculta y con data-si-falla="quitar" se
      elimina si no carga (p. ej. la foto de un local aún no subida). El
      evento "error" de una imagen no sube por el DOM, pero se puede escuchar
      en fase de captura desde window; registrarlo aquí, antes del <body>,
      asegura que ninguna falla se escape.
   ===================================================================== */
(function () {
    'use strict';

    if ('IntersectionObserver' in window && !window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
        document.documentElement.classList.add('hs-revelar');
    }

    window.addEventListener('error', function (e) {
        var img = e.target;
        if (!img || img.tagName !== 'IMG' || !img.dataset || !img.dataset.siFalla) {
            return;
        }
        if (img.dataset.siFalla === 'quitar') {
            img.remove();
        } else {
            img.hidden = true;
        }
    }, true);
})();
