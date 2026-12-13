# Iconos de librería, barra sin letras y Perfil — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (proyecto: delegar en `interfaz-pixel`). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sustituir los iconos propios «raros» por Material Symbols descargados por icono, barra inferior solo iconos con destino Perfil, HUD con corazón/moneda/fuego de librería y pantalla Perfil básica.

**Architecture:** Vector drawables generados desde los SVG oficiales de Google (`res/drawable/ic_*.xml`, sin dependencia nueva) consumidos con `painterResource`. El shell gana el cuarto destino Perfil; el HUD de Inicio/Mercado usa los iconos nuevos conservando semántica y cotas B1.

**Tech Stack:** Kotlin + Compose Material3, Material Symbols (Rounded, Apache-2.0 vía Google Fonts/icons), Robolectric.

**Spec:** `docs/superpowers/specs/2026-12-12-aldea-viva-design.md` §8 (actualización 2026-12-13 aprobada por el usuario).

## Global Constraints

- Sin dependencia nueva de iconos (nada de `material-icons-extended`). Iconos solo como XML en `res/drawable/`.
- Textos dentro de pantallas intactos. La barra inferior pierde el texto *visible* pero conserva `contentDescription` por destino («Inicio», «Mercado», «Mercado negro», «Perfil») y estado seleccionado; los humos pasan a tocarla por `contentDescription`.
- Contraste y cotas existentes no regresan: píldoras del HUD sobre cristal ya testeadas; el chip de texto de racha desaparece pero su semántica («Racha: N días») vive en el segmento del fuego.
- El agente principal commitea/pushea; subagentes sin commit. Fuera del lote: `gradle.properties` suelto.

---

### Task 1: Iconos Material Symbols + HUD con corazón/moneda/fuego (interfaz-pixel)

**Files:**
- Create: `app/src/main/res/drawable/ic_nav_home.xml`, `ic_nav_store.xml`, `ic_nav_moon.xml`, `ic_nav_person.xml`, `ic_heart_filled.xml`, `ic_heart_empty.xml`, `ic_coin.xml`, `ic_fire.xml`, `ic_shield.xml`, `ic_hourglass.xml`, `ic_coffee.xml`, `ic_boots.xml`, `ic_seed.xml`, `ic_umbrella.xml`, `ic_flask.xml`, `ic_tent.xml`, `ic_dice.xml`, `ic_backpack.xml`, `ic_clothes.xml`, `ic_hat.xml`, `ic_stats.xml`, `ic_calendar.xml`, `ic_settings.xml` (nombres exactos; si un símbolo no existe con ese nombre en Rounded, usa el equivalente más cercano y dilo: p. ej. `footprints`→`hiking`, `hard_hat`→`hiking`).
- Modify: `ui/screens/HomeScreen.kt` (HUD), `ui/screens/MarketScreen.kt` (píldora de monedas), `ui/components/PixelWidgets.kt` (corazones), `ui/components/PixelIcons.kt` solo si un icono de tienda se sustituye por drawable (misma clave de icono).

**Interfaces:**
- Produce: drawables consumibles como `painterResource(R.drawable.ic_…)` con `Icon(..., tint = …)` (paths sin fillColor propio o con `#FF000000` para que el tint mande; verificar en captura).
- HUD: corazones de librería (relleno `HeartRed` token / contorno apagado), moneda `ic_coin` junto a la cifra en las píldoras de monedas de Inicio y Mercado, y segmento de fuego `ic_fire` + días **dentro/junto a la píldora de monedas** con `contentDescription` «Racha: N días». Se retira el chip de texto «Racha: N días · +X %» de la fila 2 (Nivel + XP quedan; la semántica del chip con elipsis+bonus se mueve al segmento del fuego incluyendo «+X %» cuando aplique, conservando el texto completo). Tienda: sustituye por drawable solo los iconos de objeto con equivalente directo (`shield`, `hourglass_top`, `coffee`, `sprout`, `umbrella`, `science`→frasco, `tent`, `casino`→dado, `backpack`) manteniendo claves y tamaños de `PixelShopIcon`; el resto sigue vectorial propio.

- [ ] **Step 1: Descarga y conversión.** Baja los SVG oficiales (repo `google/material-design-icons`, símbolos Rounded 24px; prueba también la ruta clásica `src/.../materialicons/24px.svg` si una ruta falla) y conviértelos a vector drawables Android (viewport 24×24, `pathFillType` cuando haya `fill-rule`). Corazón lleno = versión FILL 1; corazón contorno = FILL 0 (o el path outline). Verifica que cada XML compila y se tiñe (una captura basta en Step 3).
- [ ] **Step 2:** Consume los iconos en HUD (Inicio y Mercado) y los huecos de tienda indicados; retira el chip de racha de la fila 2 integrando fuego+bonus en la píldora de monedas.
- [ ] **Step 3:** Suite completa verde (`testDebugUnitTest assembleDebug`, JDK 21) y lectura de capturas de Inicio/Mercado en claro y oscuro: fuego y moneda reconocibles, corazones llenos/vacíos distinguibles, sin solapes nuevos a 411dp.
- [x] **Step 4: Informe** (sin commit): iconos creados con símbolo de origen de cada uno, qué huecos se sustituyeron en tienda, resultado real de Gradle, desviaciones. **Hecha**: 23 drawables Material Symbols (sustituciones: `footprint`, `potted_plant`, `camping`, `construction` por inexistencia de los nombres pedidos), HUD con corazón/moneda/fuego y chip de racha retirado (semántica conservada en el segmento del fuego), verificado a 320dp/fuente ×1.3.

### Task 2: Barra solo iconos con Perfil + pantalla Perfil (interfaz-pixel)

**Files:**
- Modify: `ui/LifeDigitalShell.kt`, `ui/screens/HomeScreen.kt` (reflect: el destino Perfil se suma a la navegación por estado del shell), tests UI (harness: taps de barra por `contentDescription`).
- Create: `ui/screens/ProfileScreen.kt`

**Interfaces:**
- Produce: cuarto destino `PERFIL` en el shell con icono `ic_nav_person` y `contentDescription = "Perfil"`; la barra muestra solo iconos (sin `Text` visible de destino) con pastilla activa y estado seleccionado; Inicio/Mercado/Mercado negro pasan a sus iconos de librería (`ic_nav_home`, `ic_nav_store`, `ic_nav_moon`).
- `ProfileScreen(onOpenStats, onOpenCalendar, onOpenConfig)`: panel de cristal sobre PLAZA velada (0.5) con tarjeta del jugador (Nivel/XP con la barra existente, monedas con `ic_coin`, racha con `ic_fire` + días y bonus, corazones de librería), sección «Equipado» (atuendo con `ic_clothes` + título; accesorio con su icono —mochila/sombrero/maceta— o texto «Sin accesorio equipado») y tres botones de cristal a Estadísticas/Calendario/Configuración reutilizando los destinos existentes del shell. Textos nuevos limitados a «Perfil»/«Equipado»/«Sin accesorio equipado» y los ya existentes de accesos.

- [ ] **Step 1:** Barra solo iconos con los 4 destinos y semántica por destino; actualiza los taps de barra en los humos a `contentDescription` sin cambiar el resto de aserciones.
- [ ] **Step 2:** `ProfileScreen` básica según la interfaz anterior, conectada en el shell con vuelta (`BackHandler` coherente con el resto: volver a Inicio).
- [ ] **Step 3:** Suite verde (135 tests) y capturas nuevas de Perfil (claro y, si el harness lo permite con night, oscuro) + barra en Inicio: cuatro iconos sin letras, pastilla activa legible, Perfil con equipado visible.
- [x] **Step 4: Informe** (sin commit). **Hecha**: barra solo iconos (Inicio/Mercado/Mercado negro/Perfil, sin texto visible, nombres y `selected` en semántica), `ProfileScreen` con tarjeta del jugador, «Equipado» y accesos reutilizando flags del shell; humos con taps por `contentDescription` y paso de Perfil en Fase 5 (135 tests).

### Task 3: Verificación paralela y cierre

- [x] `probador-dispositivo`: emulador oscuro/claro — barra solo iconos con Perfil accesible, HUD (corazones, moneda, fuego), Perfil completo, Mercado; instalar con `adb install -r` por WiFi si el usuario lo pide en el momento (su Pixel ya está vinculado). **PASA** en emulador con la build previa a las correcciones (Perfil con Mochila equipada verificado; menor: botón Configuración cortado a fuente ×1.3 fuera del HUD).
- [x] `revisor`: estático — drawables sin dependencia nueva, cero hex nuevos fuera de tema/escenas, textos de pantalla intactos, semántica de barra/HUD correcta (fuego anuncia racha completa con bonus), sin regresión de contraste. **NO APTO inicial** por B1 (`ic_hat` era un martillo); **APTO en re-revisión** tras las correcciones (sombrero propio en Perfil, corazón vacío en claro 3.19:1, limpieza de código muerto).
- [x] Correcciones, suite verde, commit verificado en `desarrollo` + push (sin `gradle.properties`). El rediseño completo de ítems de tienda y tarjetas de misión espera la referencia del usuario (siguiente iteración, no incluida aquí).
