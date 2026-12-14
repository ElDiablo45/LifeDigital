# Tienda por rarezas — plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (proyecto: delegar en `interfaz-pixel`). Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rehacer la vista de objetos de la Tienda (y su detalle al tocar) como cartas oscuras con borde resplandeciente por rareza, según la referencia del usuario y su tabla de rarezas.

**Architecture:** Enum de presentación `ShopRarity` (solo UI) con tokens de color en `PixelTheme`; filas anchas oscuras en el Mercado (objetos y ropa) e Inventario; detalle en `Dialog` con la misma tarjeta. Sin cambios de dominio, textos de pantalla ni lógica de compra (los humos adaptan el gesto: tocar fila → detalle → Comprar).

**Tech Stack:** Kotlin + Compose Material3, drawables Material Symbols ya locales (+ `ic_check` nuevo), `Dialog`.

**Spec:** `docs/superpowers/specs/2026-12-12-aldea-viva-design.md` §9 (tabla literal del usuario).

## Global Constraints

- Rarezas **exactas** del usuario: Básico ⚪ `Dado del destino`, `Reloj de arena` · Común 🟢 `Café del granjero`, `Botas ligeras` · Rara 🔵 `Semilla misteriosa`, `Escudo` · Épica 🟣 `Paraguas de racha`, `Frasco de vida` · Legendaria 🟠 `Día de acampada`. Etiquetas de chip literales: «Básico», «Común», «Rara», «Épica», «Legendaria».
- Ropa provisional: Mochila Rara · Caballero Épica · Sombrero de explorador Épica · Bárbaro Legendaria · Mago Legendaria.
- Cartas oscuras en ambos temas (degradado casi negro azulado), borde 2dp del color de rareza + resplandor (sombra ambiental del color); texto blanco sobre la carta; chips de rareza con texto oscuro sobre el color (≥4.5:1, verificado en test).
- «Nuevo» conserva su condición actual; aspecto: píldora verde con icono check.
- Precios, límites, descripciones y lógica de compra intactos. El flujo pasa a: tocar fila → detalle → Comprar/Equipar dentro del detalle.
- El agente principal commitea/pushea; fuera del lote: `gradle.properties`.

---

### Task 1: Tienda por rarezas con detalle (interfaz-pixel)

**Files:**
- Create: `app/src/main/res/drawable/ic_check.xml` (símbolo `check` de Material Symbols Rounded, misma conversión que la Task 1 de iconos)
- Modify: `ui/theme/PixelTheme.kt` (tokens `RarityBasico #C9CBD6`, `RarityComun #22C55E`, `RarityRara #3B82F6`, `RarityEpica #A855F7`, `RarityLegendaria #F97316` en `PixelColors`), `ui/screens/MarketScreen.kt`, `ui/components/PixelKit.kt` si el componente de carta queda compartido, `ThemeContrastTest.kt`
- Test/harness: `FaseMercadoSmokeTest.kt`, `Fase5AppSmokeTest.kt` (flujo de compra vía detalle)

**Interfaces:**
- Produce: `enum ShopRarity { BASICO, COMUN, RARA, EPICA, LEGENDARIA }` en la capa UI con `label` («Básico»/«Común»/«Rara»/«Épica»/«Legendaria») y `color` desde tokens; función de mapeo por clave de objeto (`dice/hourglass/coffee/light_boots/mystery_seed/shield/streak_umbrella/life_flask/camping_day`) y de cosmético según Global Constraints. Componente de fila oscura reutilizable para objetos, ropa e inventario (compacto con acción para inventario).

- [ ] **Step 1: Test de contraste primero (rojo)**: pares texto-oscuro (`#14100A` o el token que definas) sobre cada color de rareza ≥4.5, nombre blanco sobre el extremo claro del degradado de carta ≥4.5, precio dorado sobre carta ≥4.5.
- [ ] **Step 2:** Tokens de rareza + `ic_check` + enum/mapeo en UI.
- [ ] **Step 3:** Filas oscuras en Mercado (objetos en 1 columna, fuera la rejilla y el banner del Escudo como pieza separada), Ropa y estilo con las mismas filas, Inventario con la carta compacta oscura conservando Usar/Quitar botones y textos. «Nuevo» verde con check donde hoy aparece.
- [ ] **Step 4:** Detalle al tocar: `Dialog` con la misma carta grande (icono, chip rareza, «Nuevo» si aplica, nombre, descripción existente, fila precio con `ic_coin` + chip de límite «2/semana» o nivel requerido en ropa, botón grande Comprar/Eequipar/Equipado con la lógica actual y su estado deshabilitado real). Cierre tocando fuera/Atrás; semántica de la fila con nombre+rareza+precio para TalkBack.
- [ ] **Step 5:** Adapta los humos de compra (tocar fila → detalle → Comprar) sin cambiar aserciones de resultado; suite completa verde (135 tests) y lectura de capturas claro/oscuro: resplandor por rareza visible, detalle legible, nada cortado.
- [x] **Step 6: Informe** (sin commit). **Hecha**: filas oscuras 1 columna con borde+resplandor de rareza, detalle en `Dialog` con Comprar dentro, Escudo como fila Rara más, Inventario en el mismo lenguaje; test de contraste de chips/carta nuevo (136 tests).
