# Inicio con personaje propio y contadores — especificación

> Estado: decisiones del usuario 2026-12-13 (sin personajes de serie: solo opción de colocar una imagen propia en Configuración; icono propio de misión hasta completarla; contador en las tres secciones). Aprobada en la conversación; pendiente de su revisión si quiere ajustar algo antes de la implementación.
> Fecha: 2026-12-13 · Complementa `2026-12-13-ui-profesional-design.md` (mismo acabado profesional oscuro).

## 1. Personaje propio en Inicio

- **Sin personajes incluidos**: la app no dibuja ni trae ninguna mascota/character. El hueco superior de Inicio existe siempre (espacio reservado); si el usuario ha colocado una imagen, se muestra ahí; si no, queda el espacio vacío (sin placeholder con dibujo).
- **Configuración → sección «Personaje»**: previsualización pequeña de la imagen actual (o texto «Sin imagen») y dos acciones: **«Elegir imagen»** (selector del sistema, cualquier imagen de la galería) y **«Quitar imagen»** (solo si hay una puesta). Sin recorte/editor: la imagen se muestra con `ContentScale.Fit` centrada en el hueco (máx. ~168dp de alto), en fondo transparente si lo tiene.
- **Persistencia 100 % local**: el archivo elegido se copia a almacenamiento interno de la app (`filesDir/character_image.<ext>` vía picker de contenido, sin permisos extra) y la ruta se guarda en BD (tabla singleton nueva en migración 6→7, ver plan). Ninguna red, ninguna cuenta. Cambiar/quitar la imagen es libre cualquier día (no es de los ajustes restringidos al lunes: no crea/edita misiones, castigos, caprichos ni resurrección).
- **Carga eficiente**: decodificación con downsampling (máx. ~1024px en el lado mayor) en IO; si el archivo desapareciera o fallara la decodificación, Inicio muestra el hueco vacío sin crash (mismo espíritu que el fallback sin 3D).
- Sin animaciones de personaje: imagen estática. El hueco no scrollea con la lista (la cabecera — saldo, nivel, personaje, accesos — permanece fija; las misiones scrollean debajo, como pidió el usuario).

## 2. Misiones: icono propio y contador por sección

- **Icono inicial**: el propio de la misión (el elegido al crearla: hoja, agua, libro…) en loseta neutra, sustituyendo al cuadrado vacío actual.
- **Al completarse**: el icono se sustituye por un **check verde en círculo** y se conserva la píldora «✓ Hecha» y el texto de cobro actuales. La fila completada mantiene su acción deshabilitada como hoy.
- **Contador en cabeceras**: «Diarias · 3/5», «Semanal…» con el mismo patrón para Semanales y Mensuales: `hechas en el periodo actual / total de misiones de esa frecuencia`, calculado en presentación desde los estados ya cargados en Inicio (sin tocar dominio). Con 0 misiones en la sección, el contador muestra `0/0` junto a su cabecera o se omite si la sección está vacía (decisión de implementación: se muestra siempre que la lista de esa frecuencia exista en pantalla; los humos no deben depender del texto nuevo).

## 3. Accesibilidad y verificación

- La imagen del personaje lleva `contentDescription = "Tu personaje"` cuando existe (decorativa informativa); el hueco vacío no anuncia nada.
- Sector «Personaje» con botones reales ≥48dp y textos «Elegir imagen»/«Quitar imagen» visibles.
- Verificación: tests de repo para la nueva persistencia (migración 6→7 con datos previos conservados + camino feliz guardar/quitar), suite completa verde, capturas de Inicio (con y sin imagen, vía captura Robolectric con imagen de prueba generada en el test o emulador) y de Configuración; probador en emulador (elegir imagen del sistema si el emulador la ofrece; si no, verificar con el archivo sembrado en los datos de la app del emulador y decirlo).

## 4. Fuera de alcance

- Personajes de serie, editor/recorte, avatares generados, sincronización, y cualquier cambio de reglas de juego. La imagen no se sube a ningún sitio.
