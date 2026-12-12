# Aldea Viva Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (proyecto: delegar en `interfaz-pixel` por tareas, verificar en cada entrega). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rehacer todas las interfaces existentes como «Aldea viva» (escenas vectoriales a pantalla completa + paneles de cristal + barra flotante), con Material Design 3 completo, sin personaje, eliminando el 3D por completo.

**Architecture:** Escenas Canvas por pestaña en `PixelBackground` (variante por pantalla, paleta por tema) con la UI en paneles de cristal (superficie del tema con alpha sobre la escena); roles M3 completos en `PixelTheme`; Home como lámina anclada sobre la plaza. Sin cambios de dominio, textos ni flujos.

**Tech Stack:** Kotlin + Jetpack Compose Material3 (BOM 2025.12.01), Nunito local, Canvas vectorial propio. Skills de diseño: `mobile-android-design`, `mobile-app-ui-design`, `ui-ux-pro-max` (cargar las tres si la sesión lo permite).

**Spec:** `docs/superpowers/specs/2026-12-12-aldea-viva-design.md` (v2 con Material 3, aprobada por el usuario).

## Global Constraints

- Textos, semántica, navegación y lógica intactos: los humos deben pasar sin cambiar aserciones (solo regeneran capturas). Excepción: quitar usos de `LocalUse3DCharacter` en el harness.
- Cero hex nuevos fuera de `PixelTheme.kt` (tokens) y las escenas de `PixelBackground.kt` (arte). Las pantallas consumen `MaterialTheme.colorScheme`/`PixelColors`.
- Contraste ≥4.5:1 texto y ≥3:1 iconos/bordes en ambos temas, incluido cristal sobre escena: el test de contraste manda.
- Targets ≥48dp; nombres y estados accesibles en botones/menús; orden de foco = visual; el color nunca es el único indicador.
- Sin dynamic color (decisión del spec §2.1). Nada de `ui/` fuera del ámbito de cada tarea; la única edición fuera de `ui/**` permitida es quitar la dependencia esceneview (Task 1).
- El agente principal commitea/pushea en `desarrollo`. Sin commit de subagentes. No incluir el `gradle.properties` suelto de Android Studio en ningún lote.

---

### Task 1: Eliminar el 3D por completo (interfaz-pixel + build mínimo)

**Files:**
- Delete: `app/src/main/java/com/dblife/app/ui/components/Scene3DCharacter.kt`, `app/src/main/assets/models/Rogue.glb`, `Knight.glb`, `Mage.glb`, `Barbarian.glb`
- Modify: `gradle/libs.versions.toml` (fuera entrada `sceneview`), `app/build.gradle.kts` (fuera `implementation(libs.sceneview)`; revisar `jvmTarget`/toolchain 21: si solo lo exigía SceneView, volver a 17 y decirlo), `ui/theme/PixelTheme.kt` (fuera `LocalUse3DCharacter`), `ui/screens/HomeScreen.kt` (fuera hueco del personaje, estado de animación transitoria y insignia de accesorio; `celebrateKey` se conserva para el vuelo de monedas), tests UI que provean `LocalUse3DCharacter provides false` (fuera el CompositionLocal).
- PixelCharacter: si tras el borrado queda sin usos en `app/src/main` fuera de previews, borrar `PixelCharacter.kt` y su preview; si un preview lo usa, dejarlo y decirlo.

**Interfaces:**
- Produce: HomeScreen sin dependencia de SceneView; la escena de Inicio queda solo con `PixelBackground` + HUD + contenido (la lámina llega en Task 4; aquí el hueco del personaje simplemente desaparece y el contenido sube).

- [ ] **Step 1: Grep previo** de `Scene3DCharacter|LocalUse3DCharacter|rememberModelInstance|sceneview` en `app/src` y anota cada uso (informe).
- [ ] **Step 2:** Borra ficheros/modelos, quita la dependencia y el CompositionLocal, limpia HomeScreen y el harness de tests.
- [ ] **Step 3:** Suite completa verde con JDK 21: `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain` (135 tests; si el conteo cambia por quitar el test nocturno del 3D, dilo). Anota el tamaño de la APK (`app/build/outputs/apk/debug/app-debug.apk`, bytes) para comparar al cierre.
- [x] **Step 4: Informe** (sin commit): usos encontrados, qué se borró, tamaño de APK antes (51.050.462 bytes en la build de la Fase 5 fix2) / después, desviaciones. **Hecha**: grep 3D a cero en `app/src`, APK 15.112.663 bytes (−35,9 MB), jvmTarget vueltos a 17 (solo SceneView exigía 21), `PixelCharacter` borrado conservando `PixelShopkeeper` (usado en Mercado negro).

### Task 2: Roles Material 3 completos + cristal + test ampliado (interfaz-pixel)

**Files:**
- Modify: `app/src/main/java/com/dblife/app/ui/theme/PixelTheme.kt`
- Test: `app/src/test/java/com/dblife/app/ui/ThemeContrastTest.kt`

**Interfaces:**
- Produce tokens M3 en ambos esquemas: `primaryContainer/onPrimaryContainer`, `secondaryContainer/onSecondaryContainer`, `tertiary/tertiaryContainer` (dorado de juego), `errorContainer/onErrorContainer`, `surfaceContainerLow/High` (o surfaceVariant si el BOM no los trae: comprobar compilando). Produce tokens de cristal en `PixelColors`: `GlassDark` = `SurfaceDark` con alpha 0.92 y `GlassLight` = blanco con alpha 0.94 (constantes `Color` con `.copy(alpha=…)` en el tema, no hex en pantallas).

- [ ] **Step 1:** Amplía el test (rojo): pares contenedor M3 de ambos temas y cristal compuesto sobre el color de escena más desfavorable (claro: `SkyTop #7EC8E3`; oscuro: `NightMid #2E7D46`→ usar el valor real de `NightMid` del tema) con helper `compuesto()` existente, ratios ≥4.5 texto / ≥3.0 bordes e iconos.
- [ ] **Step 2:** Ejecuta el test y confirma el rojo por tokens ausentes.
- [ ] **Step 3:** Implementa roles y tokens de cristal en `PixelTheme.kt` (sin dynamic color). Las pantallas aún no los consumen salvo lo que compile por esquema.
- [x] **Step 4:** Suite verde; informe con ratios nuevos (sin commit). **Hecha**: roles contenedor M3 en ambos temas (`surfaceContainer*` sí compila en el BOM fijado), terciario dorado, `GlassDark/GlassLight` listos; bordes ajustados por contraste contra escena (`#8480A0`/`#645C81`, misma familia, precedente §2).

### Task 3: Escenas por pantalla y barra flotante (interfaz-pixel)

**Files:**
- Modify: `ui/components/PixelBackground.kt`, `ui/LifeDigitalShell.kt`, `ui/theme/PixelTheme.kt` (solo si faltan tokens de velo)

**Interfaces:**
- Produce: enum/tipo de escena (`PLAZA`, `MARKET`, `ALLEY`, `WORKSHOP`) consumido por parámetro en `PixelBackground(scene = …, modifier)`; la plaza actual es la base de PLAZA (casitas/colinas/valla/sol-luna) con mejora de paleta por tema ya existente. MARKET añade puestos con toldos y banderines en la franja baja; ALLEY es PLAZA nocturna cerrada con arco/faroles; WORKSHOP es PLAZA muy simplificada y atenuada (formas grandes, sin detalle fino).
- Produce: barra inferior flotante de cristal en el shell (margen 16dp lateral, 12dp inferior + insets), pastilla activa `secondaryContainer`, icono+etiqueta siempre, semántica M3 de seleccionado, alturas de `PixelSpacing` respetadas en el contenido (el truco: el shell reserva el alto total barra+respiro para que nada quede oculto).

- [ ] **Step 1:** Implementa variantes de escena y velo (velo = rectángulo `background` con alpha 0.55–0.7 según pantalla, lo aplica cada pantalla o el propio fondo con parámetro `veilAlpha`; si lo aplica la pantalla, que sea un token).
- [ ] **Step 2:** Barra flotante en `LifeDigitalShell` sin cambiar destinos, textos ni semántica (`Icons`/etiquetas actuales, estado seleccionado expuesto).
- [ ] **Step 3:** Suite verde + leer capturas regeneradas (Inicio/Mercado ya cambian de fondo): sin textos cortados, barra sin tapar contenido.
- [x] **Step 4: Informe** (sin commit). **Hecha**: enum `PixelScene` (PLAZA intacta, MARKET con puestos y toldos, ALLEY nocturna cerrada siempre, WORKSHOP simplificada) + `veilAlpha`; barra inferior flotante de cristal con pastilla `secondaryContainer`, insets y semántica M3. MARKET/ALLEY/WORKSHOP se consumen en Tasks 4–5.

### Task 4: Inicio como lámina sobre la plaza (interfaz-pixel)

**Files:**
- Modify: `ui/screens/HomeScreen.kt` (y `PixelKit.kt` solo si un componente lo exige)

**Interfaces:**
- Consume: escena PLAZA a sangre, tokens de cristal de Task 2, barra flotante de Task 3.
- Produce: Inicio sin hueco de personaje (Task 1), HUD en píldoras de cristal sobre la escena (mismas semánticas y cotas anti-desborde B1), accesos Calendario/Estadísticas/Configuración como botones de cristal sobre el borde, lámina inferior (radio superior 28dp, cristal) con Diarias/Semanales/Mensuales y encargos (loseta de icono, progreso animado, +1/Completar, estados temporizador/salud, castigos y resurrección con sus textos actuales sobre la lámina). Entrada de la lámina con subida ≤300ms una sola vez por sesión (recordar con `rememberSaveable` local; sin repetir en recomposición).

- [ ] **Step 1:** Recompone HomeScene: fondo PLAZA a sangre, HUD flotante, lámina anclada con el contenido scrolleable existente dentro (mismo orden de foco visual→lectura).
- [ ] **Step 2:** Suite verde; leer capturas claro/oscuro de Inicio: HUD sin solape a 411dp, lámina con radio y borde, sin textos cortados. Verificar la captura 320dp/fuente ×1.3 del HUD si el harness temporal sigue disponible; si no, dilo.
- [x] **Step 3: Informe** (sin commit). **Hecha**: plaza a sangre + HUD de cristal con cotas B1 intactas, lámina al 56 % con accesos a caballo del borde (`PixelGlassButton`) y entrada única de 280ms con `rememberSaveable`; en claro la franja visible es sobre todo cielo (las casitas quedan tras la lámina, se transparentan como siluetas). Queda para la pasada visual de Task 6/probador: captura 320dp/fuente ×1.3 del HUD no regenerada (cotas intactas en código).

### Task 5: Mercado, Mercado negro, Configuración, Calendario y Estadísticas (interfaz-pixel)

**Files:**
- Modify: `ui/screens/MarketScreen.kt`, `ui/screens/BlackMarketScreen.kt`, `ui/screens/ConfigScreen.kt`, `ui/screens/CalendarScreen.kt`, `ui/screens/StatsScreen.kt`

**Interfaces:**
- Mercado: escena MARKET; tarjeta destacada Escudo grande de cristal; rejilla de objetos y «Ropa y estilo» en cristal (iconos grandes existentes de atuendo/accesorio sin preview 3D); Inventario al final. Mercado negro: escena ALLEY siempre de noche; capricho del día en tarjeta grande centrada. Configuración: escena WORKSHOP con velo fuerte y secciones en paneles de cristal (campos/switches/selectores actuales). Calendario: panel de cristal sobre PLAZA atenuada (marcas ✓/✕ y anillo intactos). Estadísticas: tarjetas de cristal sobre plaza atenuada.

- [ ] **Step 1:** Restiliza cada pantalla consumiendo tokens/cristal/escenas; cero hex nuevos fuera de tema/escenas; textos y semántica intactos (incluidas descripciones del Calendario y estados deshabilitados reales).
- [ ] **Step 2:** Suite verde; leer todas las capturas regeneradas (mercado, ropa, config, calendario claro/oscuro, estadísticas): legibilidad sobre escenas, sin cortes.
- [x] **Step 3: Informe** (sin commit). **Hecha**: Mercado sobre MARKET, Mercado negro sobre ALLEY siempre nocturno, Configuración sobre WORKSHOP con velo 0.65, Calendario/Estadísticas con velo 0.5 y paneles de cristal; textos y lógica intactos, cero hex nuevos.

### Task 6: Verificación paralela y cierre

- [x] `probador-dispositivo`: emulador Pixel_9 oscuro y claro — Inicio (lámina, completar misión con check/monedas), Mercado, ropa, Mercado negro, Configuración, Calendario, Estadísticas; HUD a 411dp; sin 3D en ninguna parte. **PASA con menores** en la build previa a las correcciones: Inicio sin personaje y HUD a fuente ×1.3 correctos; menores (recorte a ×1.3 del botón Configuración y «Mercado negro», toldos lavados tras el cristal claro, casitas tras la lámina en claro) registrados.
- [x] `revisor`: estático — grep 3D vacío en `app/src/main` (salvo dominio), cero hex fuera de tema/escenas, cero cambios de lógica/textos, test de contraste cubre contenedores M3 y cristal sobre escena, semántica de navegación flotante. **NO APTO inicial** por B1/B2 de contraste; **APTO en re-revisión** tras corregirlos.
- [x] Correcciones, suite verde, commit verificado en `desarrollo` + push (sin `gradle.properties`). APK final 15.509.479 bytes (frente a 51.050.462 sin Filament). PR a `main` `v0.6` solo tras visto bueno del usuario en su Pixel.
