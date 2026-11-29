-- =============================================================================
-- Fotos de productos en Supabase Storage (bucket "imagenes", carpeta productos/)
-- -----------------------------------------------------------------------------
-- Cambio de DATOS, no de esquema: solo actualiza producto.url_imagen.
-- Ejecutar UNA vez, a mano, en el SQL Editor de Supabase.
--
-- Hay una foto por modelo, nombrada con el código de una de sus tallas. Cada
-- UPDATE le pone esa foto a TODAS las tallas del modelo (mismo nombre), así no
-- cambia al elegir otra talla. Se guarda la ruta relativa al bucket: la web le
-- antepone hoseg.imagenes.base-url.
--
-- Reemplaza las URLs anteriores, que apuntaban a imágenes de otras tiendas.
-- Para deshacerlo, ver la sección "Deshacer" al final.
-- =============================================================================

BEGIN;

-- Gorro de lana Layo (HSG-ACC-001)
UPDATE producto SET url_imagen = 'productos/HSG-ACC-001.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-ACC-001');

-- Bufanda Paucartambo (HSG-ACC-002)
UPDATE producto SET url_imagen = 'productos/HSG-ACC-002.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-ACC-002');

-- Guantes de lana Omacha (HSG-ACC-003)
UPDATE producto SET url_imagen = 'productos/HSG-ACC-003.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-ACC-003');

-- Chalina Ccatca (HSG-ACC-004)
UPDATE producto SET url_imagen = 'productos/HSG-ACC-004.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-ACC-004');

-- Chullo andino (HSG-ACC-005)
UPDATE producto SET url_imagen = 'productos/HSG-ACC-005.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-ACC-005');

-- Medias de alpaca (HSG-ACC-006)
UPDATE producto SET url_imagen = 'productos/HSG-ACC-006.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-ACC-006');

-- Mochila artesanal Höség (HSG-ACC-007)
UPDATE producto SET url_imagen = 'productos/HSG-ACC-007.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-ACC-007');

-- Botella reutilizable Höség (HSG-ACC-008)
UPDATE producto SET url_imagen = 'productos/HSG-ACC-008.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-ACC-008');

-- Café Bourbon · Yesica Llanqui (HSG-CAF-001)
UPDATE producto SET url_imagen = 'productos/HSG-CAF-001.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-CAF-001');

-- Café Typica · Eulogia Kehuarucho (HSG-CAF-002)
UPDATE producto SET url_imagen = 'productos/HSG-CAF-002.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-CAF-002');

-- Casaca Älpafill Cusco (HSG-CAS-001, HSG-CAS-002, HSG-CAS-004)
UPDATE producto SET url_imagen = 'productos/HSG-CAS-001.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-CAS-001');

-- Chaleco Älpafill (HSG-CAS-003)
UPDATE producto SET url_imagen = 'productos/HSG-CAS-003.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-CAS-003');

-- Poncho Älpafill (HSG-CAS-005)
UPDATE producto SET url_imagen = 'productos/HSG-CAS-005.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-CAS-005');

-- Chompa Älpafill (HSG-CAS-006)
UPDATE producto SET url_imagen = 'productos/HSG-CAS-006.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-CAS-006');

-- Cortavientos Älpafill (HSG-CAS-007)
UPDATE producto SET url_imagen = 'productos/HSG-CAS-007.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-CAS-007');

-- Coffee cup by Fluye - 360ml (HSG-MER-001)
UPDATE producto SET url_imagen = 'productos/HSG-MER-001.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-MER-001');

-- Polo Höség Café (HSG-MER-002)
UPDATE producto SET url_imagen = 'productos/HSG-MER-002.jpg'
 WHERE nombre = (SELECT nombre FROM producto WHERE codigo = 'HSG-MER-002');

COMMIT;

-- Comprobación: todas las tallas de cada modelo con la misma foto
SELECT nombre, string_agg(codigo, ', ' ORDER BY codigo) AS tallas,
       count(DISTINCT url_imagen) AS fotos_distintas, min(url_imagen) AS url_imagen
  FROM producto
 GROUP BY nombre
 ORDER BY nombre;

-- =============================================================================
-- Deshacer: valores de url_imagen que había antes de este script
-- =============================================================================
/*
BEGIN;
UPDATE producto SET url_imagen = NULL WHERE codigo = 'HSG-ACC-008';
UPDATE producto SET url_imagen = 'https://www.allpacraft.com/api/media/images/products/atelier-mincul/85717-v1.png' WHERE codigo = 'HSG-ACC-002';
UPDATE producto SET url_imagen = 'https://static.wixstatic.com/media/a8f897_83855acd3dfd44b1a79e2bd28bf268c4~mv2.png/v1/crop/x_77,y_64,w_330,h_401/fill/w_197,h_240,al_c,q_85,usm_0.66_1.00_0.01,enc_avif,quality_auto/Dise%C3%B1o%20sin%20t%C3%ADtulo%20(8).png' WHERE codigo = 'HSG-CAF-001';
UPDATE producto SET url_imagen = 'https://static.wixstatic.com/media/a8f897_110aa5dcddf4422d880c4a761858692a~mv2.png/v1/crop/x_97,y_51,w_301,h_367/fill/w_197,h_240,al_c,q_85,usm_0.66_1.00_0.01,enc_avif,quality_auto/Dise%C3%B1o%20sin%20t%C3%ADtulo%20(7).png' WHERE codigo = 'HSG-CAF-002';
UPDATE producto SET url_imagen = 'https://hosegstore.com/cdn/shop/files/CasacaAmarilla_048.jpg?v=1733596304' WHERE codigo = 'HSG-CAS-001';
UPDATE producto SET url_imagen = NULL WHERE codigo = 'HSG-CAS-002';
UPDATE producto SET url_imagen = NULL WHERE codigo = 'HSG-CAS-004';
UPDATE producto SET url_imagen = NULL WHERE codigo = 'HSG-CAS-003';
UPDATE producto SET url_imagen = 'https://pe.kunastores.com/cdn/shop/files/167437--4.jpg?format=webp&v=1774369092&width=1600' WHERE codigo = 'HSG-ACC-004';
UPDATE producto SET url_imagen = 'https://solalpaca.pe/cdn/shop/products/16155-C005-2.jpg?v=1744729798&width=2048' WHERE codigo = 'HSG-CAS-006';
UPDATE producto SET url_imagen = 'https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcTTWvntAKPiPXFNqv5prMglSi-U3Zw9X7NbUMHY-i0d3MzxBI00_F4xBg&s=10' WHERE codigo = 'HSG-ACC-005';
UPDATE producto SET url_imagen = 'https://static.wixstatic.com/media/a8f897_a6cd8f4549b242cbbb0fcbe04575f9e2~mv2.png/v1/crop/x_112,y_2,w_260,h_478/fill/w_162,h_279,al_c,q_85,usm_0.66_1.00_0.01,enc_avif,quality_auto/Dise%C3%B1o%20sin%20t%C3%ADtulo%20(9).png' WHERE codigo = 'HSG-MER-001';
UPDATE producto SET url_imagen = NULL WHERE codigo = 'HSG-CAS-007';
UPDATE producto SET url_imagen = 'https://drive.google.com/file/d/1swC_WI9jrhru56l7iw2CZLP-twpwviHW/view' WHERE codigo = 'HSG-ACC-001';
UPDATE producto SET url_imagen = 'https://http2.mlstatic.com/D_NQ_NP_717545-MPE87475805160_072025-O-guantes-lana-alpaca-mitones-solapa-tapa-adultos-naturales-pe.webp' WHERE codigo = 'HSG-ACC-003';
UPDATE producto SET url_imagen = 'https://ecuadorstores.com/wp-content/uploads/2022/01/Soft-Alpaca-Socks-with-Llama-Design-Wholesale-from-Ecuador.webp' WHERE codigo = 'HSG-ACC-006';
UPDATE producto SET url_imagen = 'https://www.artesanum.com/content/upi/8/34298/4/79c51ba2f5adb51.jpg' WHERE codigo = 'HSG-ACC-007';
UPDATE producto SET url_imagen = 'https://static.wixstatic.com/media/a8f897_05601d9a89a6468383c4a61cdf4d8f6c~mv2.png/v1/fill/w_235,h_298,al_c,q_85,usm_0.66_1.00_0.01,enc_avif,quality_auto/Dise%C3%B1o%20sin%20t%C3%ADtulo%20(10).png' WHERE codigo = 'HSG-MER-002';
UPDATE producto SET url_imagen = NULL WHERE codigo = 'HSG-CAS-005';
COMMIT;
*/
