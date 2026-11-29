# Fotos de productos, locales y evidencia de impacto

Las fotos que aporta el negocio **no se guardan en el repositorio ni en la base
de datos como archivos**. Viven en el bucket público `imagenes` de Supabase
Storage, en el mismo proyecto que la base:

```
imagenes/
├── productos/   HSG-CAS-001.jpg, HSG-ACC-002.jpg …   (una por modelo, nombrada por código)
├── locales/     hoseg-house.jpg, hoseg-larcomar.jpg …
└── evidencia/   01-Entrega-de-abrigos-en-Cusco.jpg …
```

La web arma cada URL a partir de una sola base:

```properties
hoseg.imagenes.base-url=${IMAGENES_URL:https://<proyecto>.supabase.co/storage/v1/object/public/imagenes}
```

Es una URL pública (la ve cualquier visitante en el HTML), no una credencial.
Para probar con las copias de `static/images/` basta con `IMAGENES_URL=/images`.
Ahí no hay fotos de productos, así que en ese caso se ve el icono de "sin foto".

Las imágenes **del diseño** (`hero-cusco.jpg`, `comunidad-cusco.jpg`,
`iconos/`) no siguen esta propiedad. Son parte de las plantillas y del CSS, y se
quedan siempre en `static/images/`.

## Reglas para cualquier foto

- **Nombres sin tildes, ñ ni espacios.** Supabase Storage rechaza esos
  caracteres y la subida falla sin avisar claramente. Usa `Ninos`, no `Niños`, y
  guiones en lugar de espacios.
- **No reemplaces un archivo con el mismo nombre para cambiar la foto.** El CDN
  y los navegadores guardan la versión anterior en caché, y la foto vieja puede
  seguir apareciendo un buen rato. Sube un nombre nuevo (`...-v2.jpg`) y
  actualiza la referencia.
- **Compresión:** JPEG (no un `.webp` renombrado), calidad ~80, lado mayor
  ≤ 1600 px, sin metadatos (los datos EXIF pueden llevar la ubicación GPS).
  Resultado esperado: 150–400 KB.
  Se usa JPEG porque cualquier herramienta lo abre: navegadores, Java
  (`ImageIO`, que no lee WebP), librerías de PDF y editores.
  Herramienta sencilla: [Squoosh](https://squoosh.app) (MozJPEG, calidad 80,
  *Resize* a 1600).
- Si una foto no carga (falta en el bucket o el nombre no coincide), la web no
  muestra una imagen rota. En productos y locales aparece el icono de respaldo,
  y en la evidencia se quita esa tarjeta de la galería.

## Productos (`productos/`)

Una foto **por modelo**, igual para todas sus tallas (catálogo, detalle y
carrito). El archivo se nombra con el **código de una de sus tallas**:
`HSG-CAS-001.jpg`.

- Proporción **4:5 vertical** (unos 1200 × 1500 px). La tarjeta y el detalle
  recortan al centro, así que una foto horizontal pierde los costados.
- Cómo elige la web la foto de un modelo (`CatalogoService.imagen`):
  1. Recorre las tallas por código y usa la primera que tenga `url_imagen`.
  2. Si ninguna lo tiene, usa `productos/<código de la primera talla>.jpg`.

  Así, una talla nueva creada desde el escritorio con el campo "URL imagen"
  vacío muestra igual la foto de su modelo.
- `url_imagen` guarda la **ruta relativa** al bucket
  (`productos/HSG-CAS-001.jpg`), y la web le antepone la base. Una URL
  completa `https://...` también funciona y se usa tal cual.

**Agregar un modelo nuevo:** sube su foto con el código de su **primera talla**
(el más bajo) y no hace falta tocar la base. Si la nombras con otro código,
escribe la ruta (`productos/HSG-XXX-NNN.jpg`) en el campo "URL imagen" de
cualquiera de sus tallas en el escritorio.

La carga inicial de `url_imagen` está en
[`docs/sql/fotos-productos-supabase.sql`](sql/fotos-productos-supabase.sql):
pone la foto a todas las tallas de cada modelo y trae al final los valores
anteriores, por si hay que deshacerlo.

## Locales (`locales/`)

Las usan el abanico de locales de **Nosotros** y la tarjeta del local en **Café**.

- Formato: `.jpg`, horizontal o cuadrada.
- Nombre: la *clave* del local, es decir, su nombre en minúsculas, sin tildes y
  con guiones (`LocalCafe.clave()`), más `.jpg`.

| Local (tabla `cafe_local`) | Archivo |
|---|---|
| Höség Café Cusco | `hoseg-cafe-cusco.jpg` |
| Hoseg House | `hoseg-house.jpg` |
| Hoseg Larcomar | `hoseg-larcomar.jpg` |
| Hoseg Marriott Lima | `hoseg-marriott-lima.jpg` |

Si se cambia el nombre de un local desde el panel, cambia su clave y hay que
subir la foto con el nombre nuevo.

Café muestra solo los locales cuyo nombre lleva «Café» (`CafeService.localesCafe`).
Nosotros muestra todos.

## Evidencia de impacto (`evidencia/`)

Galería de **Nosotros**. **Solo fotos reales de entregas o plantaciones**. Fotos
de banco presentadas como «evidencia» serían engañosas.

Qué fotos se muestran, y en qué orden, lo decide la lista
[`src/main/resources/fotos-evidencia.txt`](../src/main/resources/fotos-evidencia.txt).
Hace falta porque un bucket no se puede «recorrer» como una carpeta. Cada línea
es:

```
archivo                                         ← el pie sale del nombre
archivo | Pie de foto con tildes y ñ            ← el pie escrito a mano
```

- El pie automático quita el número inicial y la extensión, y pasa los guiones
  a espacios: `01-Entrega-de-abrigos-en-Cusco.jpg` → «Entrega de abrigos en Cusco».
- Como el archivo no puede llevar tildes, el pie con tildes se escribe después
  de `|`: `04-Ninos-con-abrigos-termicos-en-los-Andes.jpg | Niños con abrigos térmicos en los Andes`.
- Las líneas vacías y las que empiezan con `#` se ignoran. Si la lista está
  vacía, la sección no aparece.

Para agregar una foto: súbela a `evidencia/` y añade su línea a la lista.

Antes de publicar, confirmar que se tiene permiso de las personas que aparecen
en la foto (sobre todo si hay niños) y de la ONG aliada.
