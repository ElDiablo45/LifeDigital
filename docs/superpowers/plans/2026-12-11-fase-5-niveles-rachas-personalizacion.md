# Fase 5 — Niveles, rachas, personalización, calendario y estadísticas: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use `subagent-driven-development` o `executing-plans`.

**Goal:** Completar el juego: las recompensas en monedas crecen con la racha, los niveles desbloquean ropa/accesorios comprables y equipables, el avatar 3D sencillo vuelve a Inicio animado por eventos (con el outfit equipado), y hay calendario de días cumplidos y estadísticas por misión.

**Avatar (decisión retomada):** se adopta **SceneView 3D** (espiga verificada): personaje sencillo sin armas (nodos de armas ocultos en runtime). Ropa = modelo glTF intercambiable (Rogue inicial, Knight/Mage/Barbarian comprables). Accesorios equipables se muestran como insignia sobre el escenario. La vía Rive/vectorial queda como alternativa documentada, no se implementa ahora.

**Economía:** sigue apartada en general; los precios de cosméticos de este plan son provisionales (mismo criterio que el resto).

**Architecture:** BD **v6** (tabla `cosmetic_state`). Bonus de racha aplicado en el núcleo único de completado (`persistProgressDelta`), calendario/estadísticas como consultas del repositorio calculadas desde misiones+completados.

**Spec:** `docs/PLAN.md` §4 (niveles/racha/personalización) y §6 Fase 5.

## Global Constraints

- Paquete `com.dblife.app`, textos en español, local. Reloj inyectable; bonus y compras idempotentes.
- Los cosméticos NO son ShopItem del Mercado semanal: catálogo propio de dominio, sin límite semanal, con nivel requerido.
- Solo el agente principal commitea/pushea (`desarrollo`). Cierre con probador (emulador) + revisor en paralelo.

---

### Task 1: Dominio/datos Fase 5 (logica-juego)

**Interfaces nuevas (exactas):**
- `GameConfig`: `streakBonusStepPercent = 10`, `maxStreakBonusPercent = 50` (+ los XP ya existentes).
- `Levels.streakBonusPercent(streakDays: Int): Int` = `min(50, (streakDays / 7) * 10)`.
- `enum CosmeticSlot { CLOTHES, ACCESSORY }`; `data class CosmeticDef(key, title, description, priceCoins, requiredLevel, slot, iconKey, modelAsset: String?)`; `object CosmeticCatalog` con:
  - `rogue` (atuendo inicial, no comprable: precio 0, nivel 1, modelo `models/Rogue.glb`)
  - `knight` 150 monedas, nivel 3, `models/Knight.glb`
  - `barbarian` 250, nivel 4, `models/Barbarian.glb`
  - `mage` 350, nivel 5, `models/Mage.glb`
  - accesorios: `backpack` «Mochila» 80, nivel 2; `hat` «Sombrero de explorador» 200, nivel 4 (iconos `backpack`/`hat` con clave = su key)
  - `flower_pot` de la semilla pasa a ser equipable como ACCESSORY (no está en el catálogo comprable, pero `equipCosmetic("flower_pot")` debe funcionar si está en inventario).
- `data class CosmeticState(equippedClothes: String = "rogue", equippedAccessory: String? = null)`.
- `enum DayKind { PERFECT, IMPERFECT, NONE, FUTURE }`; `data class CalendarDay(date: LocalDate, kind: DayKind)`.
- `data class MissionStatistics(missionId, missionName, frequency, totalCompletions, currentStreakPeriods, bestStreakPeriods, lastCompletedPeriodKey: String?)` y función pura en `domain/Stats.kt`: `fun missionStatistics(missions: List<Mission>, completions: List<CompletionRecord>): List<MissionStatistics>` con `data class CompletionRecord(missionId, periodKey, rewarded)`.
- `GameRepository` además: `val cosmetics: Flow<CosmeticState>`, `suspend fun buyCosmetic(key: String): Boolean`, `suspend fun equipCosmetic(key: String): Boolean`, `suspend fun unequipAccessory(): Boolean`, `suspend fun calendarMonth(yearMonth: YearMonth): List<CalendarDay>`, `suspend fun statistics(): List<MissionStatistics>`.

**Reglas:**
1. **Bonus de racha:** en `persistProgressDelta`, las monedas al completar = base × (1 + bonus/100) con `bonus = Levels.streakBonusPercent(player.streakDays)` leído en la misma transacción (la liquidación previa ya actualizó la racha). XP no se multiplica por racha (solo el café lo duplica).
2. **Cosméticos:** `buyCosmetic` exige nivel ≥ requerido, monedas y no poseerlo; descuenta atómico, da inventario y deja log de compra (clave `cosmetic-<key>-<uuid>`), sin límite semanal. `equipCosmetic` exige propiedad; CLOTHES sustituye el atuendo, ACCESSORY sustituye el accesorio (la maceta vale). `unequipAccessory` limpia el accesorio.
3. **Calendario:** por cada día del mes: FUTURE si > hoy; NONE si no había diarias creadas en/antes de ese día; PERFECT si todas esas diarias tienen completion ese día con qty ≥ objetivo; IMPERFECT en otro caso (incluidos días pasados sin liquidar aún). El camping pasado no se recuerda: se acepta y se documenta.
4. **Estadísticas:** total = completions con `rewarded`; racha actual = periodos consecutivos completados contando hacia atrás desde el último completado (diaria: días consecutivos por periodKey fecha; semanal: semanas ISO consecutivas; mensual: meses consecutivos); mejor = mayor racha histórica. Sin completados → ceros y último null.
5. **BD v6:** nueva tabla `cosmetic_state` (singleton id=1, `equippedClothes TEXT NOT NULL DEFAULT 'rogue'`, `equippedAccessory TEXT`). Migración 5→6 + cadena completa registrada.

**Tests:** bonus (0→50 % por tramos, tope 50; recompensa diaria con racha 7 paga 11 y con racha 35 paga 15 en repo con FakeClock construyendo días perfectos), `buyCosmetic` (sin nivel no cobra, sin monedas no cobra, compra sube inventario una vez, repetir no duplica), `equipCosmetic` (no poseído false; outfit y accesorio cambian el estado; flower_pot equipable tras obtenerla por semilla o por inserción en test vía flujo semilla existente), `unequipAccessory`, calendario (mes con días perfectos/imperfectos/futuros/sin misiones), estadísticas puras (racha actual/mejor con huecos, semanal y mensual) + integración repo, migración 5→6 y cadena 1→6.

- [x] Tests en verde; sin tocar `ui/` ni `system/`. (131 tests: bonus de racha en el núcleo común, cosméticos con nivel, calendario/estadísticas y migración 5→6 verificados.)

### Task 2: UI Fase 5 (interfaz-pixel)

- **Avatar en Inicio:** vuelve `Scene3DCharacter` al hueco del personaje con el modelo del atuendo equipado (`CosmeticDef.modelAsset`), armas ocultas para los 4 modelos (amplía la lista de nodos ocultos a espadas/hachas/varitas/libros/escudos de Knight/Mage/Barbarian, conservando casco/sombreros como parte del atuendo), cámara fija sin autoFit y fallback pixel si `LocalUse3DCharacter=false` (Robolectric) o el modelo no carga. Animación por eventos como en la integración anterior (Idle base, `Jump_Idle` al completar/resucitar, `Hit_A` al perder vida, `Death_A`→`Lie_Idle` a 0 vidas). El accesorio equipado se muestra como insignia con su icono en una esquina del escenario.
- **HUD:** el chip de racha añade «· +X%» solo si el bonus es > 0 (con racha 0 sigue «Racha: 0 días» intacto para los humos). El chip de nivel no cambia su texto («Nivel X»).
- **Mercado — sección «Ropa y estilo»** tras la rejilla de objetos: tarjeta por cosmético comprable con icono, título, descripción, «Nivel <n>» y precio; botón «Comprar» deshabilitado sin nivel/saldo/pendiente; si ya se posee: «Equipar» (o «Equipado» deshabilitado si es el actual). Debajo, fila del accesorio equipado con «Quitar» si lo hay. Compras de cosméticos no cuentan para el límite semanal de la rejilla.
- **Calendario** (acceso desde Inicio, junto a Configuración): rejilla mensual con botones de mes anterior/siguiente, cabecera «MMMM yyyy» en español, celdas con número y color (perfecto verde, imperfecto rojo suave, futuro gris, hoy con anillo). Sin textos cortados.
- **Estadísticas** (acceso desde Inicio): lista de tarjetas por misión con nombre, frecuencia, «Completadas: N», «Racha: X periodos (mejor Y)» y último periodo; estado vacío en español si no hay misiones.
- Humo nuevo `Fase5AppSmokeTest`: crear+completar una diaria → abrir Calendario (ver el número de hoy y el título del mes) → volver → Estadísticas (ver la misión con «Completadas: 1») → Mercado: ver la tarjeta «Mochila» con «Nivel 2» y «Comprar» deshabilitado. Capturas fase5-*.

- [x] Suite completa en verde (132 tests) con JDK 21; capturas legibles sin pixel nuevo. Defecto del salto corregido tras dos verificaciones en emulador (hundimiento en reposo y desaparición con remonte por `key()`): solución final = control manual de animación sin remontar el nodo (`playingAnimations.clear()` + `animator.resetBoneMatrices()` + `playAnimation`) y `autoCenterContent = false` con encuadre manual; verificado en emulador en dos ciclos salto→Idle consecutivos. Menores del revisor aplicados: jarra del Bárbaro oculta (`mug`), comentario de liberación corregido, descripciones semánticas por tipo de día en Calendario con aserción en el humo y nota honesta sobre días de acampada. Queda registrado M3 (equipar/quitar cosméticos habilitado a 0 vidas: solo presentación, las compras sí se bloquean).

### Task 3: Revisión paralela y cierre

- [x] `probador-dispositivo`: emulador Pixel_9 (avatar 3D en Inicio con outfit por defecto, completar una misión y ver el salto, Mercado de ropa, Calendario y Estadísticas) + humos; `revisor`: bonus aplicado una sola vez en el núcleo común, niveles/equipar y migración v6, en estático en paralelo. Revisor APTO sin bloqueantes (menores M1–M9 registrados; M1/M2/M4/M6 corregidos en esta pasada).
- [x] Correcciones, suite verde, commit en `desarrollo` + push. PR a `main` (`v0.6`) tras visto bueno del usuario. Acabada la Fase 5, solo quedará la pasada general de corrección/perfeccionamiento (menores registrados, economía, toolchain Java 25/Gradle) que el usuario pidió dejar para el final.
- [x] Pendiente del usuario: revisar la Fase 5 en el Pixel (comprar/equipar un atuendo con nivel real y ver el cambio de modelo; validar pasos de Health Connect de la Fase 4) y dar el visto bueno para fusionar `v0.6`. **Cerrado 2026-12-14**: el usuario dio el visto bueno y se fusiona como `v0.6` (los atuendos ya no tienen modelo 3D al que volver —el 3D se eliminó después—, y la validación de pasos reales de Health Connect queda como revisión manual suya en el Pixel).
