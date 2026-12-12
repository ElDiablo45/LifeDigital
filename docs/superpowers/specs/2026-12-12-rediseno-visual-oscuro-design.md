# Rediseño visual oscuro/claro — especificación de diseño

> Estado: **propuesta para revisión del usuario** (brainstorming, ruta arquitectónica). Sin implementar hasta aprobación.
> Fecha: 2026-12-12 · Fuente de diseño: skill `ui-ux-pro-max` (búsqueda `dark mode gaming entertainment mobile`, diales variance 6 / motion 7 / density 4) + `references/pro-rules.md`; los ficheros `ux-guidelines.csv` y `stacks/jetpack-compose.csv` no venían en la instalación de la skill y las búsquedas por esos dominios fallaron: la accesibilidad se rige por la tabla de prioridades de la propia skill y por `pro-rules.md`, no por resultados inventados.

## 1. Dirección aprobada por el usuario

- **Tema doble por sistema**: oscuro y claro (`isSystemInDarkTheme()`), ambos con el mismo lenguaje. Referencia visual del usuario: interfaces oscuras tipo T3 Code (fondo casi negro azulado, tarjetas un paso más claras, borde fino, radios generosos, acento único).
- **Intensidad sobria con acentos**: base oscura tranquila; el color de juego (violeta de marca, dorado de monedas, verde de acción, rojo de vidas/peligro) aparece solo en acciones y recompensas.
- **Nunito incluida** como fuente de la app (ficheros locales en `res/font`, sin red en runtime): redondeada, estilo juego, con soporte completo de español (á é í ó ú ü ñ ¡ ¿). Roboto del sistema queda como fallback automático de Compose si un peso fallara.
- Alcance: **todas las interfaces** — Inicio, Mercado, Mercado negro, Configuración, Calendario, Estadísticas, diálogos y barra inferior. Sin cambios de dominio, datos ni lógica.

## 2. Tokens semánticos (única fuente en `ui/theme/PixelTheme.kt`)

Se sustituye el esquema claro único por dos `ColorScheme` (oscuro y claro) y se amplía `PixelColors` con tokens semánticos por tema. Regla de la casa: nada de hex sueltos por pantalla; los componentes leen tokens.

### Oscuro (base de la propuesta ui-ux-pro-max, ajustada a la referencia del usuario)

| Token | Valor | Uso |
|---|---|---|
| background | `#0D0D17` | Fondo de pantalla |
| surface | `#14121F` | Superficies base |
| card | `#1C1A2B` | Tarjetas |
| cardElevated | `#262238` | Tarjetas elevadas, diálogos, menús |
| border | `#322E4D` | Bordes de tarjeta (≥3:1 sobre fondo en elementos interactivos) |
| textPrimary | `#F2F1F8` | Texto principal (≥4.5:1 sobre card) |
| textSecondary | `#A7A3BC` | Texto secundario (≥4.5:1 sobre card) |
| textDisabled | `#6E6A82` | Deshabilitado (solo lectura, sin acción) |
| primary (violeta) | `#7C3AED` contenedor / `#A78BFA` texto-acento | Marca, botón principal, indicador de tab |
| gold | `#F6C445` | Monedas, XP, racha |
| greenAction | `#57D977` con texto oscuro `#06130B` | Acción principal (+1, Completar, Comprar) |
| danger | `#F2555A` | Vidas, castigos, errores |
| info | `#5B8DEF` | Avisos neutros |

### Claro (evolución de la tienda lavanda actual, mismo esqueleto)

| Token | Valor | Uso |
|---|---|---|
| background | `#F4F2FF` | Fondo |
| surface/card | `#FFFFFF` | Tarjetas |
| cardElevated | `#FFFFFF` con sombra suave | Diálogos |
| border | `#DDD6F3` | Bordes (≥3:1 en interactivos) |
| textPrimary | `#241A38` | Texto principal |
| textSecondary | `#5E5480` | Secundario (≥4.5:1 sobre blanco) |
| primary | `#6C2BD9` | Marca/botón principal |
| gold text | `#9A6B00` (solo texto); `#F6C445` solo relleno con texto oscuro | Monedas/XP |
| greenAction | `#2E7D46` con texto blanco | Acción principal |
| danger / info | `#C62636` / `#2F5FD0` | Peligro / avisos |

### Forma, espacio y tipo

- Radios: tarjeta 20dp, tarjeta pequeña/chip 12dp, botón 16dp, píldora total en HUD y chips de estado. Esquinas generosas = lenguaje de juego.
- Espaciado: se conserva el sistema actual (`PixelSpacing`: margen 16dp, pasos 8/12/16, botón 48dp, campo 56dp) — ya cumple el ritmo 4/8dp de `pro-rules.md`.
- Tipo: Nunito (700/800 titulares y botones, 400/600 cuerpo, 900 solo cifras del HUD si encaja). Escala actual de `SoftTypography` se mantiene en tamaños; solo cambia la familia. El sistema debe respetar el tamaño de texto del sistema (Dynamic Type): nada de tamaños fijos que recorten al ampliar.
- Iconos: se conserva el sistema vectorial propio (`PixelIcons.kt` / `PixelShopIcon`, validado en fases anteriores); mismos tamaños tokenizados, sin emojis como iconos estructurales.

## 3. Componentes e interacción

Construir/restilar un kit pequeño de componentes de tema (en `ui/components/` o en las pantallas si ya existen equivalentes) para que ninguna pantalla invente su estilo:

- **Botón principal** (violeta, gradiente sutil vertical): ripple + escala de presión 0.97 sin desplazar layout; altura 48dp; deshabilitado con token deshabilitado real (no tappable, semántica `disabled`).
- **Botón de acción de juego** (verde): mismo esqueleto, texto oscuro en oscuro / blanco en claro.
- **Tarjeta**: fondo `card`, borde 1dp `border`, radio 20dp, sombra mínima en oscuro (solo elevación por tono) y suave en claro.
- **Píldoras HUD** (vidas, monedas, nivel, racha): fondo `cardElevated` semitransparente sobre la escena, borde fino; corazones vacíos con token apagado **y** contador textual ya existente (el color nunca es el único indicador).
- **Barra XP**: pista `surface`, relleno dorado con animación de valor (tween 400ms); texto de nivel siempre visible.
- **Barra inferior**: fondo `surface` con borde superior `border`; item activo con pastilla violeta e icono+etiqueta (≤5 destinos, comportamiento atrás predecible — ya cumple la guía de navegación).
- **Diálogos**: `cardElevated`, radio 24dp, scrim 60 % negro; campos con etiqueta visible (nunca solo placeholder) y error junto al campo.
- **Feedback**: toda acción con respuesta visual ≤150ms; listas con stagger breve solo en la primera aparición (fade+slide 300–450ms escalonado); cambio de pestaña con crossfade corto; movimiento reducido: si `LocalPixelBreathing` está apagado (tests) o el sistema pide menos animación, se muestran los estados finales sin coreografía. Nada de animar width/height.

## 4. Pantallas

- **Inicio**: la escena usa la variante **noche** en oscuro (existen `NightTop/NightMid/NightLow` en la paleta desde la Fase 1) y día en claro; el avatar 3D no cambia (control manual de animación de la Fase 5 intacto). Tarjetas de misión con progreso animado y check con spring al completar; temporizador/salud con su contador y estado textual.
- **Mercado y Mercado negro**: rejilla de objetos y sección «Ropa y estilo» con tarjetas oscuras/clara según tema, insignia de nivel legible, estados Comprar/Equipar/Equipado deshabilitados con token real.
- **Configuración**: secciones con títulos y tarjetas; switches/selectores con semántica accesible ya presente, solo restilizados.
- **Calendario**: rejilla con perfecto/imperfecto/futuro distinguibles **también por icono o forma**, no solo color (hoy se distingue por anillo; perfecto puede llevar check pequeño).
- **Estadísticas**: tarjetas con cifras Nunito 800 y etiquetas secundarias tokenizadas.
- **Eco del sistema**: barra de estado acorde al tema (iconos claros en oscuro) vía `WindowInsets`/activity appearance, sin tocar permisos.

## 5. Accesibilidad (checklist `pro-rules.md` aplicada)

1. Contraste: texto normal ≥4.5:1 y texto grande/iconos con significado ≥3:1 **en ambos temas**, verificado por test unitario que calcule ratios de los pares principales de tokens (nuevo test JVM en `ui/`).
2. Targets táctiles ≥48dp en Android (ya cumple `ButtonHeight`); iconos pequeños con área expandida.
3. Todo control con nombre accesible y estado (seleccionado/deshabilitado) expuesto; iconos decorativos ocultos del árbol de accesibilidad donde acompañen texto visible.
4. Orden de foco = orden visual; ningún contenido oculto tras barra inferior ni bajo safe areas (se conservan los paddings actuales).
5. El color nunca es el único indicador: estados con texto, icono o forma además del tinte.
6. Movimiento reducido respetado y tamaños de texto del sistema sin recortes (capturas a 411dp y con fuente grande en emulador).
7. Pictogramas consistentes: una sola familia vectorial, tamaños por token.

## 6. Verificación

- Suite JVM completa en verde (los humos asertan textos/semántica, que no cambian; las capturas se regeneran y se revisan visualmente en **ambos temas** forzando night/notnight en Robolectric si el harness lo permite, y si no, en emulador con `cmd uimode night`).
- Test nuevo de contraste de tokens (pares texto/fondo principales en oscuro y claro).
- `probador-dispositivo`: pase completo en emulador en oscuro y en claro (Inicio con 3D, salto y reposo, Mercado y ropa, Calendario, Estadísticas, Configuración), capturas comparadas.
- `revisor`: revisión estática del diff (sin hex fuera de tema, sin cambios de lógica, checklist de accesibilidad).

## 7. Fuera de alcance

- Cambios de reglas, Room, navegación o textos (solo estilo y tokens).
- Nuevos iconos: se reutiliza `PixelIcons.kt`; si el pase revela un hueco (p. ej. check de día perfecto), se añade un vector mínimo en el mismo estilo.
- Luz/tema manual en ajustes de la app: se sigue al sistema, sin interruptor propio.
