# UI profesional y seria — especificación de diseño

> Estado: **aprobada por el usuario el 2026-12-13** (mockups antes/después vistos y aceptados con correcciones). Sustituye el acabado «Aldea viva» (escenas ilustradas, cristal, resplandores de tarjeta) por una UI sobria tipo herramientas profesionales (referencias del usuario: ajustes/tableros oscuros con paneles gris oscuro, bordes finos, iconos de línea, acento azul).
> Skills aplicadas: las tres (`ui-ux-pro-max` — checklist y contraste; `mobile-android-design` — Material 3/Compose; `mobile-app-ui-design` — jerarquía, zona del pulgar, precio como valor).

## 1. Decisiones (usuario, 2026-12-13)

1. **Solo tema oscuro profesional.** Se elimina el tema claro y el seguimiento del sistema: un único esquema oscuro siempre. (Los humos con qualifier `night` siguen válidos; los diurnos pasan a representar el mismo tema único.)
2. **Barra inferior con icono + etiqueta** (estándar M3), destinos: Inicio, Mercado, **Contrabando** (renombrado desde «Mercado negro» — etiqueta visible y nombre accesible; el título de la pantalla pasa también a «Contrabando»), Perfil.
3. **Iconos de línea fina tipo Lucide** en toda la app (conversión por icono desde los SVG oficiales de Lucide a vector drawables locales, sin dependencia pesada): navegación, corazón, moneda (`circle-dollar-sign` o `coins`), fuego, y los de tienda/misiones/configuración. Sustituyen a los Material Symbols rellenos actuales y a los logos canvas «raros» que queden.
4. **Tipografía: se mantiene Nunito** (decisión expresa del usuario frente a Roboto). Escala tipográfica actual conservada.
5. **Correcciones del usuario sobre el mockup aprobado:**
   - Inicio: **espacio superior** (cabecera compacta con nivel/XP y saldos) y **las misiones scrollean debajo** en la lista.
   - Precio en tienda: **icono de moneda + precio en amarillo** (también en el detalle).
   - **Resplandor de la rareza en el borde del icono**: la tarjeta es neutra (gris oscuro, borde fino), pero la loseta del icono lleva borde del color de su rareza con un resplandor suave de ese color. La rareza además se nombra con puntito + texto de color (tabla del spec anterior §9: Básico/Común/Rara/Épica/Legendaria, mismos mapeos).
6. Sin escenas ilustradas ni velos: `PixelBackground` deja de usarse en pantallas (se retira su uso; el componente se elimina si queda sin llamantes). Sin animaciones decorativas de juego: entradas mínimas, progreso y checks con tweens cortos (movimiento reducido respetado).

## 2. Tokens (único esquema oscuro, en `PixelTheme.kt`)

| Token | Valor | Uso |
|---|---|---|
| background | `#0A0A0B` | Fondo de toda la app |
| surface | `#141416` | Paneles y tarjetas |
| surfaceElevated (containerHigh) | `#1B1B1E` | Diálogos, menús, tiles |
| border (outline) | `#262628` | Bordes de panel (1dp) |
| textPrimary | `#F5F5F5` | Títulos y valores |
| textSecondary | `#A1A1AA` | Subtítulos y valores secundarios (≥4.5:1 sobre surface) |
| textMuted | `#8E8E96` | Solo texto ≥14sp bold o secundario grande; si no, usar textSecondary |
| accent (primary) | `#2563EB` contenedor / `#60A5FA` texto e indicadores | Botón principal, activo, progreso |
| priceGold | `#FACC15` | Precios con moneda en tienda (y solo ahí) |
| danger | `#F2555A` | Corazones llenos, errores, castigos |
| success | `#22C55E` | «Nuevo», completadas |

Los tokens de rareza del spec anterior se conservan (mismos hex) pero solo tiñen: borde+resplandor de la loseta del icono, puntito y texto de la etiqueta de rareza. El esquema claro actual se elimina (sin `isSystemInDarkTheme()`): `PixelTheme` aplica siempre el esquema oscuro profesional; los pares de contraste del test se reescriben a este único sistema (los pares claros dejan de aplicar).

## 3. Componentes y pantallas

- **Barra inferior**: franja pegada abajo (`#0E0E10` con borde superior fino), 4 destinos icono+etiqueta 11sp; activo en blanco con punto azul bajo la etiqueta; inactivos en gris. Targets ≥48dp. Sin píldora flotante ni cristal.
- **Inicio**: cabecera compacta con respiro superior (saldo en una fila discreta: corazón+5 · moneda+60 · fuego+2 —iconos de línea—, y «Nivel 2» + barra XP fina azul), fila de accesos (Configuración/Calendario/Estadísticas) como botones neutros con icono+texto, y **lista de misiones scrolleable debajo**: filas-panel con checkbox cuadrado (relleno azul con check al completar), título, subtítulo gris (progreso/temporizador/salud), barra de progreso fina y acción a la derecha (+1 / Completar / Actualizar, texto azul o secundario). Castigos/resurrección como paneles de aviso neutros con icono de línea.
- **Tienda**: título + saldo con moneda; buscador falso decorativo NO (sin funcionalidad de búsqueda en el dominio: no se añade campo inútil — a lo sumo, nada). Filas neutras: loseta del icono con **borde y resplandor de rareza**, nombre, puntito+texto de rareza, «Nuevo» verde con check, precio amarillo con moneda a la derecha. Detalle al tocar: misma loseta con resplandor, rareza, nombre, descripción, precio amarillo, chip de límite o nivel, botón Comprar azul. Ropa e Inventario con el mismo patrón (sin resplandor de tarjeta, solo en la loseta).
- **Contrabando** (antes Mercado negro): misma pantalla y lógica, renombrada en título y destino; estilo profesional neutro (sin callejón ilustrado): cabecera, tarjeta del capricho del día (icono de línea, descripción, precio amarillo, Comprar) y vales como filas neutras.
- **Perfil**: estilo ajustes — filas icono+etiqueta+valor (Nivel/Experiencia, Monedas, Racha, Vidas), sección Equipado (atuendo/accesorio con icono de línea) y accesos con chevron.
- **Configuración, Calendario, Estadísticas**: paneles neutros usuario `surface` con borde fino sobre fondo plano; Calendario conserva marcas ✓/✕ y descripciones; todo el contenido y la semántica actuales intactos.
- **Diálogos**: superficie elevada neutra, radio 16dp; el scrim M5 sigue registrado (sin `scrimColor` en el BOM).

## 4. Accesibilidad (no se relaja nada)

Contraste ≥4.5:1 texto y ≥3:1 iconos/bordes interactivos con el nuevo sistema (test actualizado al esquema único, incluidos precio amarillo sobre tarjeta y acento azul); targets ≥48dp; nombres y estados accesibles en botones, barra y menús (el destino «Contrabando» se anuncia tal cual); el color de rareza nunca es la única señal (siempre texto de la rareza); tamaños de texto del sistema y 320dp verificados en humos/emulador (la cabecera de Inicio con espacio superior no debe recortar la primera misión: la lista scrollea).

## 5. Verificación y fuera de alcance

Suite verde (los humos se adaptan solo donde cambian nombres visibles —«Contrabando»— o desaparecen fondos), capturas claro/oscuro ya no aplican (tema único: se verifica el único tema), probador en emulador, revisor, commit en `desarrollo`. Fuera: dominio/datos/lógica, animación del vuelo de monedas se conserva (es funcional, no decorativa de escena), sombrero/atuendos siguen como iconos propios si Lucide no tiene equivalente claro (se decide por icono en la Task 1 y se documenta).
