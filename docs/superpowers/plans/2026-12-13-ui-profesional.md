# UI profesional y seria — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (proyecto: delegar en `interfaz-pixel`). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sustituir el acabado «Aldea viva» por una UI oscura profesional: tema único oscuro, iconos de línea Lucide, barra icono+etiqueta con «Contrabando», Inicio con espacio superior y lista scrolleable, tienda neutra con resplandor de rareza solo en la loseta del icono y precios en amarillo.

**Architecture:** Un único `darkColorScheme` profesional en `PixelTheme` (sin claro ni sistema); iconos Lucide convertidos a vector drawables locales por icono; las pantallas dejan de usar `PixelBackground`. Dominio, textos (salvo «Contrabando») y flujos intactos.

**Tech Stack:** Kotlin + Compose Material3, Lucide (SVG oficial → vector drawables), Nunito (se mantiene).

**Spec:** `docs/superpowers/specs/2026-12-13-ui-profesional-design.md` (aprobada con las correcciones del usuario).

## Global Constraints

- Tema único oscuro siempre (sin `isSystemInDarkTheme()`); el cualificador `night` de Robolectric ya no cambia nada visual.
- Cero hex nuevos fuera de `PixelTheme.kt` y las escenas retiradas; la loseta del icono de tienda es el único sitio con color de rareza (borde + resplandor suave).
- Contraste test actualizado al sistema único (precio amarillo, acento azul, superficies) ≥4.5 texto / ≥3.0 iconos y bordes interactivos.
- Sin dependencia nueva de iconos (ni `material-icons-extended` ni el paquete completo de Lucide): drawables por icono generados desde los SVG oficiales.
- El agente principal commitea/pushea; fuera del lote: `gradle.properties`.

---

### Task 1: Tema único profesional + iconos Lucide por icono (interfaz-pixel)

**Files:**
- Create: `app/src/main/res/drawable/ic_lucide_*.xml` para: home, store, moon, user, heart, heart-filled (relleno vía `fillColor` en el mismo path), circle-dollar-sign (moneda), flame, shield, hourglass, coffee, sprout, umbrella, flask-conical, tent, dices, backpack, footprints, settings, calendar, chart-column (o bar-chart-3 según nombre actual en Lucide), search, check, x, chevron-right, shirt, hard-hat.
- Modify: `ui/theme/PixelTheme.kt`, `ThemeContrastTest.kt`

**Interfaces:**
- Produce: esquema único oscuro con los tokens del spec §2 (`PixelColors` profesionales + `priceGold #FACC15` + accent `#2563EB/#60A5FA`); los drawables Lucide con `strokeColor` neutro para que el `tint` de Compose mande (strokeWidth 2 en viewport 24).

- [ ] **Step 1: Test de contraste primero (rojo)** reescribiendo los pares al sistema único: texto primario/secundario sobre `surface`, blanco sobre accent `#2563EB`, precio `#FACC15` sobre `surface`, texto acento `#60A5FA` sobre `background`, rareza: texto de chip oscuro sobre cada color de rareza (se conservan los 5 pares, ya ≥4.5).
- [ ] **Step 2:** Descarga los SVG de Lucide (repo `lucide-icons/lucide`, `icons/<nombre>.svg`) y conviértelos a vector drawables (stroke: `strokeColor="#FF000000"`, `strokeWidth=2`, `strokeLineCap=round`/`strokeLineJoin=round` según el SVG; sin fill salvo heart-filled/flame si se quieren sólidos — decide por icono y documéntalo). Si un nombre no existe en Lucide actual, usa el equivalente más cercano y dilo (`footprints` existe; `chart-column` puede ser `bar-chart-3` en versiones viejas: verifica en el repo).
- [ ] **Step 3:** Reescribe `PixelTheme` a esquema único oscuro profesional (fuera claro y `isSystemInDarkTheme()`); conserva `PixelSpacing`, Nunito y los tokens de rareza. Los humos diurnos verán el tema oscuro: deben seguir verdes (solo cambian capturas).
- [x] **Step 4:** Suite verde; informe con la tabla icono Lucide→drawable y sustituciones, ratios nuevos, resultado real de Gradle (sin commit). **Hecha**: esquema único oscuro profesional (aliases de compatibilidad temporales para pantallas), 27 iconos `ic_lucide_*` con tint verificado en hoja temporal, test reescrito al sistema único (136 tests). Pendientes para Task 2: ramas `isSystemInDarkTheme()` y tokens `*Light` en componentes, uso de `PixelBackground` en pantallas.

### Task 2: Pantallas profesionales completas (interfaz-pixel)

**Files:**
- Modify: `ui/LifeDigitalShell.kt`, `ui/screens/HomeScreen.kt`, `ui/screens/MarketScreen.kt`, `ui/screens/BlackMarketScreen.kt`, `ui/screens/ConfigScreen.kt`, `ui/screens/CalendarScreen.kt`, `ui/screens/StatsScreen.kt`, `ui/screens/ProfileScreen.kt`, `ui/components/PixelKit.kt`, `ui/components/PixelWidgets.kt`, `ui/components/PixelIcons.kt` según consumo real de iconos/tokens.
- Delete (si quedan sin llamantes): `ui/components/PixelBackground.kt` y previews asociadas.

**Interfaces:**
- Consume: tokens e iconos de Task 1.
- Produce: barra inferior pegada icono+etiqueta (Inicio/Mercado/**Contrabando**/Perfil, activo blanco + punto azul, inactivos gris; sin cristal ni flotante); Inicio con cabecera compacta (espacio superior, saldo con iconos de línea: corazón, moneda, fuego; Nivel+XP fina) y **lista de misiones scrolleable** con filas profesionales (checkbox, título, subtítulo, barra fina, acción texto); Tienda con filas neutras y **loseta del icono con borde+resplandor de rareza**, precio amarillo con moneda, «Nuevo» con check, detalle en la misma línea (botón azul); Contrabando renombrado (destino, contentDescription y título de pantalla «Contrabando»); Perfil/Config/Calendario/Stats como paneles neutros sin escenas ni velos. Los humos se adaptan solo en el renombre «Contrabando» y en086 taps que dependan de textos viejos de la barra (`onNodeWithText` vuelve a ser válido con etiqueta visible).

- [ ] **Step 1:** Shell: barra pegada icono+etiqueta con «Contrabando» (destino `MERCADO_NEGRO` puede conservar el enum interno; la etiqueta visible y el contentDescription cambian a «Contrabando»).
- [ ] **Step 2:** Inicio: cabecera con espacio + lista scrolleable de encargos profesionales (semánticas y textos actuales; HUD con iconos Lucide, fuego+moneda como en Task 1 de la iteración anterior pero en línea fina y sin chip de racha).
- [ ] **Step 3:** Tienda/Contrabando: filas neutras con loseta resplandeciente por rareza y precio amarillo; detalle profesional (botón azul); título «Contrabando» en la pantalla; Inventario/Ropa con el mismo patrón.
- [ ] **Step 4:** Perfil/Config/Calendario/Stats sin escenas (fondo plano `background`, paneles `surface`): conserva marcas ✓/✕ del Calendario y toda la semántica.
- [ ] **Step 5:** Retira usos de `PixelBackground`; si queda sin llamantes, borra el componente y sus previews. Suite verde (136 tests) + lectura de capturas (tema único): sin escenas en ninguna pantalla, resplandor solo en losetas, precio amarillo legible.
- [x] **Step 6: Informe** (sin commit). **Hecha**: barra pegada icono+etiqueta con «Contrabando», Inicio con cabecera y lista scrolleable, Tienda neutra con resplandor solo en loseta y precio amarillo, Contrabando renombrado, paneles neutros en el resto; escenas/`PixelBackground` y drawables Material viejos retirados (136 tests).

### Task 3: Verificación paralela y cierre

- [x] `probador-dispositivo`: emulador Pixel_9 — Inicio (cabecera + scroll de misiones, completar una), Tienda (lista por rarezas, detalle con Compra real si hay saldo), Contrabando (renombre visible), Perfil; font_scale 1.3 en HUD; sin tema claro (uimode night no debe cambiar nada). **PASA** (build previa a B1/micro-fix; menor ×1.3 «Completar» corregido después y verificado con captura temporal).
- [x] `revisor`: estático — esquema único oscuro sin restos de claro/escenas, iconos Lucide sin dependencia, contraste del sistema único cubierto por test, textos intactos salvo «Contrabando», semántica de barra nueva (etiquetas «Contrabando») correcta. **NO APTO inicial** por B1 (iconos de misión multicolor); **APTO en re-revisión** tras B1/micro-fix.
- [x] Correcciones, suite verde, commit verificado en `desarrollo` + push (sin `gradle.properties`). Instalar en el Pixel del usuario por WiFi (`adb install -r`) si está alcanzable en el momento.
