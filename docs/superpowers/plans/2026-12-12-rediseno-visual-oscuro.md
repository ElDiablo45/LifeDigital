# Rediseño visual oscuro/claro — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (proyecto: delegar en `interfaz-pixel` por tareas, verificar en cada entrega). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rehacer todas las interfaces de dbLife con doble tema oscuro/claro del sistema, base oscura sobria con acentos de juego, Nunito incluida y accesibilidad verificable por test de contraste.

**Architecture:** Tokens semánticos por tema en `PixelTheme.kt` (dos `ColorScheme`, oscuro y claro; `PixelColors` conserva nombres usados por las pantallas y añade los tokens nuevos). Las pantallas dejan de leer hex sueltos y pasan a tokens/`MaterialTheme.colorScheme`. Sin cambios en dominio, datos, navegación ni textos.

**Tech Stack:** Kotlin + Jetpack Compose (Material3), Nunito en `res/font` (400/600/700/800/900, latin+latin-ext, OFL), Robolectric para humos y test de contraste.

**Spec:** `docs/superpowers/specs/2026-12-12-rediseno-visual-oscuro-design.md` (aprobada por el usuario 2026-12-12: oscuro+claro del sistema, sobrio con acentos, Nunito incluida).

## Global Constraints

- Solo `ui/**`, `res/font/` y tests UI. Prohibido tocar `core/`, `domain/`, `data/`, `system/` y manifiestos/build (salvo `MainActivity` solo para apariencia de system bars si hace falta: preferir hacerlo desde el tema con `SideEffect`).
- Textos y semántica intactos: los humos existentes deben seguir verdes sin cambiar aserciones (salvo regenerar capturas).
- Contraste: texto normal ≥4.5:1, iconos/bordes con significado ≥3:1, **en ambos temas**, demostrado por test.
- Targets táctiles ≥48dp; color nunca como único indicador; movimiento corto y respetando movimiento reducido (`LocalPixelBreathing` apagado en tests = estados finales).
- El agente principal commitea/pushea en `desarrollo`. Sin commit de los subagentes.

---

### Task 1: Fuentes Nunito, tema dual y test de contraste (interfaz-pixel)

**Files:**
- Create: `app/src/main/res/font/nunito_*.ttf` (ya descargadas y committeadas por el agente principal: regular/semibold/bold/extrabold/black, verificada cobertura á ñ ¡ ¿ ú)
- Modify: `app/src/main/java/com/dblife/app/ui/theme/PixelTheme.kt`
- Test: `app/src/test/java/com/dblife/app/ui/ThemeContrastTest.kt` (nuevo, Robolectric como el resto de humos)

**Interfaces:**
- Produce: `PixelTheme` sigue siendo el contenedor único; internamente elige `darkColorScheme`/`lightColorScheme` con `isSystemInDarkTheme()`. `PixelFontFamily` pasa a ser la `FontFamily(Nunito…)` construida con `Font(R.font.nunito_*, FontWeight.*)`.
- Produce tokens nuevos en `PixelColors` (nombres exactos): `BgDark #0D0D17`, `SurfaceDark #14121F`, `CardDark #1C1A2B`, `CardDarkElevated #262238`, `BorderDark #322E4D`, `TextDarkPrimary #F2F1F8`, `TextDarkSecondary #A7A3BC`, `TextDarkDisabled #6E6A82`; claro: `BgLight #F4F2FF`, `BorderLight #DDD6F3`, `TextLightPrimary #241A38`, `TextLightSecondary #5E5480`, `GoldTextLight #9A6B00`, `GreenLight #2E7D46`. Los tokens de juego existentes (dorados, verdes, corazones) se conservan.

- [ ] **Step 1: Test de contraste en rojo.** `ThemeContrastTest`: helper WCAG (luminancia relativa sRGB + ratio) y aserciones: oscuro — `TextDarkPrimary/CardDark`, `TextDarkSecondary/CardDark`, `TextDarkPrimary/BgDark`, blanco/`ShopPurpleTop` (#6C2BD9), texto oscuro `Color(0xFF06130B)`/`Color(0xFF57D977)`, `BorderDark/BgDark` ≥3.0; claro — `TextLightPrimary/Blanco`, `TextLightSecondary/Blanco`, blanco/`GreenLight`, `GoldTextLight`/`Blanco`, `BorderLight/Blanco` ≥3.0. Ratios de texto ≥4.5.
- [ ] **Step 2: Ejecutar y ver fallar** (los tokens nuevos no existen): `.\gradlew.bat testDebugUnitTest --tests "com.dblife.app.ui.ThemeContrastTest"`.
- [ ] **Step 3: Implementar tema dual + Nunito** en `PixelTheme.kt` con los valores del spec §2. `SoftColorScheme` pasa a dos esquemas; `PixelTheme` elige por `isSystemInDarkTheme()`. Shapes y `PixelSpacing` intactos. Apariencia de system bars acorde al tema mediante `SideEffect` en `PixelTheme` sobre la `Activity` (guardando null-safe: solo si hay activity).
- [ ] **Step 4: Suite completa** con JDK 21 (`JAVA_HOME=C:\Users\mdavi\.jdks\jbr-21.0.11`): `testDebugUnitTest assembleDebug` en verde, 133 tests (132 + contraste). Los humos pueden regenerar capturas: leerlas y confirmar que el claro se ve como antes (sin cambios de pantalla en esta tarea salvo fuente).
- [x] **Step 5: Informe** (sin commit): tokens creados, ratios reales medidos por el test, capturas. **Hecha** (134 tests): desviación aprobada — bordes `#6E6A8F` (oscuro, 3.79:1) y `#8F84B8` (claro, 3.41:1) en vez de los hex del spec, porque a 1.4–1.5:1 no cumplían el mínimo 3:1 de accesibilidad. Pendiente para Task 2: la píldora «Racha: 0 días» queda solapada por la barra XP con Nunito más ancha (ver captura del humo).

### Task 2: Kit de componentes y pantallas (interfaz-pixel)

**Files:**
- Modify: `ui/screens/HomeScreen.kt`, `ui/screens/MarketScreen.kt`, `ui/screens/ConfigScreen.kt`, `ui/screens/CalendarScreen.kt`, `ui/screens/StatsScreen.kt`, `ui/LifeDigitalShell.kt`, `ui/components/PixelIcons.kt` (solo si falta algún icono: check de día perfecto), `ui/theme/PixelTheme.kt` (ajustes de tokens si el contraste lo exige).

**Interfaces:**
- Consume: tokens y temas de Task 1 (`MaterialTheme.colorScheme` + `PixelColors`).
- Produce: lenguaje visual único en todas las pantallas.

- [ ] **Step 1: Componentes base** (donde no existan, crearlos pequeños en las propias pantallas siguiendo el patrón actual): botón principal violeta con presión escala 0.97 (sin desplazar layout) + ripple; botón verde de acción; tarjeta (fondo/borde/radio por tema); píldoras HUD; barra XP con relleno animado (tween ≤400ms, sin animar medidas); barra inferior con pastilla activa; diálogos con `cardElevated` + scrim 60%.
- [ ] **Step 2: Restilizar pantallas** consumiendo solo tokens (cero hex nuevos por pantalla): Inicio (escena: gradiente día en claro / noche `NightTop→NightLow` en oscuro — la lógica del 3D y el control manual de animación NO se tocan), Mercado + Mercado negro + sección Ropa y estilo, Configuración, Calendario (perfecto también con marca no-color: check o punto, además del verde), Estadísticas.
- [ ] **Step 3: Interacción**: feedback de toque ≤150ms en todo lo tappable; stagger de entrada solo primera aparición (sin repetir en recomposiciones); crossfade de pestaña ya existente si lo hay, no añadir ninguno nuevo; estados deshabilitados con semántica real.
- [ ] **Step 4: Suite + capturas en ambos temas**: regenerar humos; para capturas oscuras, si Robolectric lo permite con `@Config(qualifiers = "night")` en un humo temporal o vía `uiMode` en emulador en Task 3. Leer cada captura: sin textos cortados a 411dp, sin hex flotantes.
- [x] **Step 5: Informe** (sin commit): pantallas tocadas, componentes creados, capturas revisadas, lo no verificable sin emulador. **Hecha** (135 tests, captura nocturna Robolectric añadida). Correcciones del revisor aplicadas antes del commit: B1 (HUD fila 2 acotado con elipsis + semántica completa, XP mín. 32dp; verificado a 320dp/fuente ×1.3), M1 (número del Calendario siempre en tinta primaria), M2 (test de contraste con pares reales y blends del Calendario), M3 (glifos 22/19sp), M4 (`PixelCardSurface` eliminado). M5 (scrim 60% en diálogos) **no aplicada**: `DialogProperties.scrimColor` no existe en el BOM 2025.12.01 fijado (verificado por compilación y javap); queda como menor registrado para retomarlo si un futuro BOM lo expone.

### Task 3: Verificación paralela y cierre

- [x] `probador-dispositivo`: emulador Pixel_9 en **oscuro** y en **claro** (`cmd uimode night yes/no`): Inicio (3D entero, salto y reposo), Mercado, Ropa y estilo, Calendario, Estadísticas, Configuración; contraste visual sin textos cortados; humos frescos. **PASA en ambos temas** (notas menores: contraste percibido justo en botones deshabilitados; la píldora de monedas se dibuja sobre la luna, decorativo).
- [x] `revisor`: estático —tokens únicos sin hex sueltos nuevos, nil cambios de lógica/dominio, checklist de accesibilidad del spec §5, que el test de contraste cubre los pares propiamente. **APTO** tras correcciones y re-revisión breve (B1 y M1–M4 cerrados; M5 menor registrado aceptado).
- [x] Correcciones si aparecen, suite verde, commit verificado en `desarrollo` + push por el agente principal. PR a `main` como **`v0.6`** solo tras visto bueno del usuario (la revisión de la Fase 5 en su Pixel sigue pendiente y puede ir en el mismo lote).
- [x] Pendiente del usuario: probar el rediseño en su Pixel (ambos temas del sistema, letra grande si la usa) y dar el visto bueno para fusionar `v0.6` (incluye Fase 5). **Cerrado 2026-12-14**: visto bueno del usuario; la iteración visual final fusionada es la UI profesional (`2026-12-13-ui-profesional`), que sustituye a este rediseño.
