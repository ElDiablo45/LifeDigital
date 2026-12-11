# Rediseño visual sin pixel art — estilo tienda de juego móvil: plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `subagent-driven-development` o `executing-plans`.

**Goal:** Retirar el estilo pixel art de toda la UI visible y rehacer el acabado con el lenguaje de la imagen de referencia del usuario (tienda de juego móvil): fondo morado vibrante, cintas doradas, banner destacado verde, tarjetas claras con iconos suaves y tipografía del sistema. El avatar 3D sigue **apartado** (sin uso, no vuelve por ahora).

**Nota de autoría:** se imita el *patrón* visual (layout/paleta de tienda móvil), no los assets, personaje ni textos del juego de la captura. Iconos y fondos serán dibujos vectoriales propios con Canvas.

**Architecture:** Solo capa `ui/`. Se mantienen las firmas públicas de componentes (`PixelBackground`, `PixelMissionIcon`, `PixelBottomIcon`, `PixelShopIcon`, `PixelHearts`, `PixelCoin`, `PixelProgressBar`, `PixelShopkeeper`, `PixelTheme`) pero sus implementaciones dejan de usar rejillas pixel y la fuente Silkscreen. `PixelCharacter` (pixel) queda solo como fallback del componente 3D apartado, sin montarse en ninguna pantalla visible.

**Spec:** mensaje del usuario 2026-12-11 («retirar el estilo pixel art y hacerlo como la imagen») + imagen de referencia de tienda móvil morada/dorada/verde.

## Global Constraints

- Textos y comportamientos existentes no cambian (mismos textos, mismos estados); solo cambia el acabado visual. Los humos Robolectric deben seguir verdes sin debilitar aserciones.
- Sin dependencias nuevas. Sin tocar core/domain/data/build/manifest (salvo borrar los TTF de fuente si ya no se referencian).
- Solo el agente principal commitea/pushea (`desarrollo`). Cierre con `revisor` + `probador-dispositivo` en emulador.

---

### Task 1: Sistema visual suave (tema, iconos, widgets, fondos)

**Files:** `ui/theme/PixelTheme.kt`, `ui/components/PixelIcons.kt`, `ui/components/PixelWidgets.kt`, `ui/components/PixelBackground.kt`, `ui/components/PixelCharacter.kt` (solo `PixelShopkeeper`), `res/font/*` (retirar si quedan sin uso).

- **Tipografía:** `PixelFontFamily` pasa a `FontFamily.Default` (Roboto del sistema). Se eliminan los archivos `res/font/silkscreen_*.ttf` si ya nadie los referencia. Esquinas generosas en el tema (`MaterialTheme.shapes` con 16/28dp) para que Material use redondeos suaves por defecto.
- **Iconos suaves:** `PixelMissionIcon`, `PixelBottomIcon` y `PixelShopIcon` se dibujan con Canvas y formas suaves (círculos, rectángulos redondeados, paths), manteniendo claves y tamaños: dado (cuadrado redondeado con puntos), reloj de arena, café (taza con asa y vapor), botas, semilla (tiesto con brote), escudo, paraguas, frasco, tienda/camping, hoja, agua, libro, paseo, corazón, estrella, sol, luna, flor (`flower_pot`). Nada de `drawPixelGrid` en estas implementaciones.
- **Widgets:** corazones con path Bézier de corazón suave (lleno/vacío), moneda como círculo dorado con brillo interior, barra de progreso con extremos redondeados y relleno degradado.
- **Fondo pueblo suave:** `PixelBackground` (día/noche) con degradado de cielo, sol/luna circulares, nubes de elipses, colinas con curvas Bézier, casitas con paredes redondeadas y tejados trapezoidales, valla y suelo: todo suave, sin rectángulos pixelados.
- **Tendero suave:** `PixelShopkeeper` pasa a personaje vectorial simple (cabeza circular, pelo/capucha con paths suaves, torso redondeado) manteniendo versión diurna/nocturna; `PixelCharacter` (pixel) no se toca salvo que lo exija el fallback apartado.

- [ ] Compila; capturas Robolectric/preview sin rastro pixel en iconos ni tipografía.

### Task 2: Pantallas con el nuevo acabado (Inicio, Mercado, Mercado negro, Configuración)

**Files:** `ui/screens/HomeScreen.kt`, `ui/screens/MarketScreen.kt`, `ui/screens/BlackMarketScreen.kt`, `ui/screens/ConfigScreen.kt`, `ui/LifeDigitalShell.kt` (barra inferior), tests UI si algún texto/estado cambia de forma (no debe cambiar el contenido).

- **Lenguaje común:** fondo morado profundo en degradado para Mercados; Inicio conserva el pueblo suave como cabecera sobre fondo claro cálido; tarjetas blancas/clara con bordes redondeados 20-28dp y sombra suave (nada de `RectangleShape` ni bordes de madera pixel); botones pill con degradado (dorado para acciones primarias de tienda, verde para comprar como en la referencia); píldoras superiores translúcidas oscuras para vidas/racha/monedas; cintas doradas con extremos en pico para títulos de sección importantes («Tienda del pueblo», «Tienda diaria» como subtítulo de la rejilla si encaja).
- **Mercado (máximo parecido a la referencia):** fondo morado; banner destacado **verde** con degradado y brillo diagonal (Escudo, con insignia de esquina «2/semana» y precio grande); rejilla 2 columnas de tarjetas claras sobre morado, cada una con loseta de icono de color propio, cinta de esquina («¡NUEVO!» solo donde ya estaba), título, descripción, insignia de límite y **botón-precio** inferior con moneda + cantidad (el precio se lee como el botón de compra de la referencia; «Comprar» puede ir como texto del botón o el precio actúa de botón, a decisión visual del implementador manteniendo el texto «Comprar» accesible para los humos).
- **Mercado negro:** misma tienda pero en variante oscura/nocturna (morado más oscuro, luna, tendero suave), oferta y vales con el mismo sistema de tarjetas/píldoras.
- **Inicio:** escena suave + tarjetas de misión claras redondeadas, botones pill; el HUD usa píldoras oscuras con corazones/moneda suaves. Sin personaje (apartado).
- **Configuración:** fondo morado claro/morado según capas, tarjetas blancas redondeadas, campos y botones pill; los textos de gating/errores no cambian.
- **Barra inferior:** píldora activa dorada/morada suave con iconos vectoriales, etiquetas completas («Mercado negro» en una o dos líneas legibles, sin recorte).

- [x] Suite completa en verde; capturas de Inicio/Mercado/Mercado negro/Configuración sin pixel (fuente, iconos, fondo) y sin textos cortados a 411 dp. (78 tests; TTF Silkscreen borrados.)

### Task 3: Revisión y cierre

- [x] `probador-dispositivo`: emulador Pixel_9 — instalar, capturar Inicio/Mercado/Mercado negro/Configuración y recorrer compra/uso de un objeto; `revisor`: que no quedan referencias visibles a pixel (fuente Silkscreen, `drawPixelGrid`, `RectangleShape` como estilo principal) ni comportamientos tocados. (Probador APTO en emulador y Robolectric; revisor APTO condicionado sin bloqueantes, línea muerta del frasco retirada.)
- [x] Commit verificado en `desarrollo` + push. (En curso en este commit.) La fusión a `main` (`v0.4`, incluye Fase 3 + rediseño) sigue esperando el visto bueno del usuario tras su revisión manual.

### Task 4: Pasada de alineación y márgenes (limpieza visual)

Auditoría sobre capturas (Robolectric 411dp + emulador) tras el visto bueno de estilo del usuario («estilo perfecto, pero fallos de diseño: márgenes y posiciones desiguales»):

- **Inicio:** sol/nubes quedan detrás de las píldoras del HUD (moneda sobre el sol, nube bajo corazones); casitas cortadas en los bordes laterales; la valla cruza ventanas/puertas; segunda fila del HUD (Nivel/Racha) no rellena el ancho; botones «+ Nueva misión» y «Configuración» de distinta altura percibida.
- **Mercado:** la cinta «¡NUEVO!» solapa la esquina del icono; filas de tarjetas con alturas/botones desalineados según la longitud de la descripción; el banner final «¡Gracias por su visita!» puede quedar pegado a la barra inferior al hacer scroll.
- **Mercado negro:** la luna se dibuja como un eclipse (dos círculos solapados), el tendero toca el título superior y «Vuelva mañana…» tiene márgenes distintos a las tarjetas.
- **Configuración y diálogos:** espacios entre secciones desiguales (encabezado→contenido), campos de distinto alto percibido y la etiqueta «OBJETIVO» del diálogo de misión se parte en dos líneas.

Corrección (solo visual, sin cambios de textos/comportamiento):

1. **Sistema de espaciado único** en el tema (margen de pantalla 16 dp en todas las pantallas, pasos 8/12/16/24, radios y alturas de botón/campo/píldora constantes) aplicado a Inicio, Mercados, Configuración, diálogos y barra inferior.
2. **Inicio:** decoración del fondo fuera de la zona del HUD (sol/nubes ya no quedan tras las píldoras), casitas enteras dentro de los márgenes, valla sobre el límite suelo/hierba sin cruzar ventanas, HUD en dos filas que ocupan todo el ancho (corazones/monedas; Nivel/Racha/barra XP), y botones de acción de la cabecera con la misma altura.
3. **Mercado:** filas de tarjetas a igual altura (`IntrinsicSize.Max` + columna con `weight(1f)` antes del precio) para que precio y «Comprar» queden alineados en horizontal en cada fila; cinta «¡NUEVO!» inset sin tapar el icono; espaciador final de scroll para que nada quede pegado a la barra inferior.
4. **Mercado negro:** luna creciente con path único (no dos círculos), tendero recolocado sin tocar el título, y todos los elementos (tarjeta de oferta, vales, botón «Vuelva mañana…») con el mismo margen lateral de 16 dp.
5. **Configuración y diálogos:** ritmo vertical uniforme (título de sección con el mismo espacio superior/inferior en todas), campos y botones a la misma altura, «OBJETIVO» en una sola línea con ancho fijo y stepper alineado a la derecha.
6. **Barra inferior:** altura fija y área de etiqueta de dos líneas constante para que Inicio/Mercado/Mercado negro queden a la misma línea base.

- [ ] Capturas de todas las pantallas (411 dp) sin solapes ni recortes, alturas de fila alineadas en la rejilla del Mercado, y suite en verde (78 tests).
