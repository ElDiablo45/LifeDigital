# Rediseño del Mercado (estilo tienda de juego móvil) + objetos con efecto: plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `subagent-driven-development` o `executing-plans`. Pasos con checkbox.

**Goal:** (1) Quitar el avatar 3D de Inicio y dejarlo apartado (código y asset quedan en el repo sin uso). (2) Rehacer el Mercado con el lenguaje visual de las tiendas de juegos móviles (fondo morado vibrante, cinta dorada, banner destacado, grid de tarjetas con cintas de esquina) y el catálogo de 9 objetos del usuario, con límites de compra semanales y efectos jugables reales.

**Nota de autoría:** la referencia es una captura de un juego de terceros; se imita el *patrón* (layout de tienda), no sus assets, personaje ni textos. Todo el arte/estructura es propio.

**Architecture:** Mismo patrón de siempre: catálogo y efectos en dominio/datos (Room BD **v4**, migración 2→3→4 en cadena), estado de efectos persistente, liquidación de periodos ampliada (días perfectos, racha, camping, semilla), XP/nivel mínimos para que el café tenga efecto. UI: `MarketScreen` rehecha + Inicio sin personaje.

**Spec:** lista de objetos del usuario 2026-12-11 (abajo). Economía general sigue apartada, pero estos precios/límites los fija el usuario aquí y mandan.

## Catálogo (precio / límite de compra por semana ISO)

| key | Objeto | Efecto al usarlo | Precio | Límite |
|---|---|---|---|---|
| `dice` | Dado del destino | Cambia un castigo pendiente por otro al azar de la lista | 15 | 2/semana |
| `hourglass` | Reloj de arena | +24 h para un castigo (deadline +1 día) | 20 | 2/semana |
| `coffee` | Café del granjero | Doble experiencia (no monedas) hasta el fin del día de activación | 25 | 2/semana |
| `light_boots` | Botas ligeras | Reduce un castigo a la mitad (marca `reduced`; el reto se cumple a medias en lo narrativo y se marca cumplido igual) | 25 | 2/semana |
| `mystery_seed` | Semilla misteriosa | Al usarla se planta; tras 3 días perfectos seguidos florece y da un adorno (`flower_pot`, sin uso) | 35 | 1/semana |
| `shield` | Escudo | Anula un castigo (existente) | 40 | 2/semana |
| `streak_umbrella` | Paraguas de racha | El próximo día no perfecto no rompe la racha (el castigo se genera igual) | 50 | 1/semana |
| `life_flask` | Frasco de vida | +1 vida o anula un castigo (existente) | 60 | 2/semana |
| `camping_day` | Día de acampada | Al usarla se reserva mañana: ese día las diarias no generan castigo ni monedas, la racha se conserva y la semilla hace pausa. Solo se puede reservar para mañana | 80 | 1/semana |

## Global Constraints

- Paquete `com.dblife.app`, textos en español, todo local. Precios/límites de esta tabla en `ShopCatalog` (dominio), no dispersos en UI.
- Reloj inyectable; compra/usos idempotentes (ningún consumo dos veces, ninguna compra sobre el límite semanal).
- El avatar 3D sale de Inicio; `Scene3DCharacter.kt` y el asset quedan en el repo **sin uso** (apartados) hasta retomar el tema del avatar.

---

### Task 1: Dominio/datos — catálogo, límites, efectos, XP y liquidación (logica-juego)

**Files:** `core/GameConfig.kt` (XP), `domain/Models.kt`, `domain/Levels.kt` (nuevo), `domain/GameRepository.kt`, `data/entity/*` (v4: `reduced` en `pending_punishments`, nueva `effect_state`), `data/dao/*`, `data/db/AppDatabase.kt` (v4 + `MIGRATION_3_4`), `data/AppContainer.kt`, `data/repository/*`, tests `RoomGameRepositoryFase3Test` ampliado o nuevo `RoomGameRepositoryMercadoTest.kt`.

**Interfaces (exactas):**
- `ShopItem(key, title, description, priceCoins, weeklyLimit, iconKey)`; `ShopCatalog` con los 9 de la tabla en ese orden (los 2 existentes conservan key/precio, ahora con límite 2). `const val FLOWER_POT = "flower_pot"` (adorno, no comprable).
- `PendingPunishment` gana `reduced: Boolean = false`.
- `data class PlayerEffects(xpBoostUntilEpochMs: Long? = null, umbrellaArmed: Boolean = false, campingRestEpochDay: Long? = null, seedPlantedEpochDay: Long? = null, seedPerfectDays: Int = 0)`; `GameRepository.effects: Flow<PlayerEffects>` y `weeklyPurchaseCounts: Flow<Map<String, Int>>` (compras de la semana ISO actual por itemKey, desde `purchase_logs`).
- `GameConfig`: `xpDaily = 10`, `xpWeekly = 30`, `xpMonthly = 100`, `fun xpForFrequency(f)`. `Levels.levelForTotalXp(totalXp: Int): Int` con umbrales acumulados `100 * level^1.5` (nivel 1→100 para el 2, +283 para el 3, …). `CompletionOutcome` gana `xpAwarded: Int = 0`.
- Usos nuevos en `GameRepository`: `rerollPunishment(punishmentId): Boolean`, `extendPunishment(punishmentId): Boolean`, `halvePunishment(punishmentId): Boolean`, `activateCoffee(): Boolean`, `armUmbrella(): Boolean`, `scheduleCamping(): Boolean`, `plantSeed(): Boolean`. (Escudo/frasco quedan como están.)

**Reglas:**
1. **Límite semanal en `buyItem`:** cuenta compras del `itemKey` en la semana ISO actual (desde `purchasedAtEpochMs`, zona del sistema como el resto del repo) y bloquea si `>= weeklyLimit`. Aplica a todo el catálogo (escudo/frasco pasan a 2/semana).
2. **XP:** al completar misión (`justCompleted`) se suma XP de la frecuencia (×2 si el café está activo en ese instante) y se recalcula el nivel, en la misma transacción que monedas/progreso. El café al activarse fija `xpBoostUntil` = inicio de mañana.
3. **Usos** (todos: exigen stock > 0, consumen 1 solo si el efecto se aplica de verdad, devuelven false sin consumir en caso contrario; el objetivo debe estar PENDING):
   - Dado: elige al azar (otro `PunishmentDef` distinto del actual por id, o por título si no hay id) y sustituye título/id del castigo; deadline intacto. Sin alternativa → false sin consumir.
   - Reloj: `deadlineEndExclusiveEpochDay += 1`.
   - Botas: `reduced = true` (si ya estaba → false sin consumir).
   - Paraguas: `umbrellaArmed = true` (si ya armado → false).
   - Camping: `campingRestEpochDay = hoy + 1` (si ya hay reserva → false). Es el «día antes» por construcción.
   - Semilla: `seedPlantedEpochDay = hoy`, contador 0 (si ya hay planta → false).
4. **Liquidación (dentro de `settle`, en orden cronológico por día desde la primera diaria):** para cada día ya cerrado: si es el día de camping → se consume la reserva, ese día las diarias no generan castigo (ni monedas: simplemente no penaliza), la racha se conserva y la semilla hace pausa. Si no: genera castigos como ya hace; luego evalúa día perfecto (≥1 diaria creada en/antes de ese día y todas completadas ese día): perfecto → racha +1 y semilla +1 si estaba plantada y el día es posterior a la planta; no perfecto → si hay paraguas armado se desarma y la racha se conserva (el castigo ya se generó), si no racha = 0; semilla: día no perfecto resetea su contador a 0. Al llegar la semilla a 3 perfectos seguidos: +1 `flower_pot` al inventario y se limpia la planta. `Player.streakDays` se persiste con el valor resultante. Repetir `settle` no duplica nada (los días ya liquidados no se reevalúan: apoyarse en `period_settlements` de diarias ya existentes y en no re-consumir paraguas/camping ya gastados).
5. **Migración 3→4:** `ALTER TABLE pending_punishments ADD COLUMN reduced INTEGER NOT NULL DEFAULT 0` (columna al final, igual que la entidad) y tabla `effect_state` singleton. Cadena 1→2→3→4 registrada; tests de migración conservando datos v1/v2.

**Tests (Robolectric + FakeClock):** límite semanal (3.er escudo misma semana false, siguiente semana true); dado cambia a otro reto y sin repuesto no consume; reloj suma 1 día y retrasa la expiración; botas marcan reduced una vez; café duplica XP de una diaria completada hoy (y no monedas) y no se duplica tras medianoche; paraguas conserva racha en un día fallido con castigo generado; camping: al día siguiente la diaria fallida no genera castigo y la racha no cae; semilla: 3 días perfectos seguidos dan `flower_pot`, un fallo intermedio resetea; racha: 2 días perfectos → `streakDays = 2`, fallo → 0; migración 3→4 conserva jugador/castigos.

- [x] Tests en verde; sin tocar `ui/`. (74/74 data+dominio; humos Fase 1/2 en rojo hasta la Task 2 porque «Escudo» ya no se ve sin scroll en el LazyColumn viejo.)

### Task 2: UI — Inicio sin avatar y Mercado estilo tienda de juego (interfaz-pixel)

**Files:** `ui/screens/HomeScreen.kt` (fuera el personaje 3D; la escena conserva fondo/HUD), `ui/screens/MarketScreen.kt` (rehecho), `ui/components/PixelIcons.kt` (iconos nuevos `dice/hourglass/coffee/light_boots/mystery_seed/streak_umbrella/camping_day` en el catálogo de iconos), `ui/theme/PixelTheme.kt` si hacen falta tokens nuevos, test nuevo `FaseMercadoSmokeTest.kt`.

**Mercado (lenguaje de la referencia, arte propio):**
- Fondo morado vibrante (`#6C2BD9`→`#4C1D95` en degradado), píldoras superiores con corazones/racha/monedas, **cinta dorada** de título «Tienda del pueblo».
- Banner destacado verde con el Escudo («Protege tu pueblo») y su precio; debajo, rejilla de 2 columnas con las 9 tarjetas: fondo claro, **cinta de esquina** («¡NUEVO!» en dado/camping), icono, nombre, descripción corta, insignia «2/semana», precio con moneda y botón «Comprar» (deshabilitado sin saldo, a 0 vidas —cartel «Cerrado hasta resucitar»—, en el límite semanal según `weeklyPurchaseCounts`, o en compra en curso).
- Sección «Inventario» con cada objeto en stock y su acción según el caso: escudo/frasco como hasta ahora; dado/reloj/botas → «Usar en el castigo más próximo» (si hay pendientes); café → «Activar hoy» (deshabilitado si ya está activo); paraguas → «Activar»; semilla → «Plantar»; camping → «Reservar para mañana» (deshabilitado si ya hay reserva); `flower_pot` → etiqueta «Adorno» sin botón.
- Tira de efectos activos (desde `effects`): «Café activo hasta el fin del día», «Paraguas armado», «Acampada mañana», «Semilla: X/3 días perfectos» según aplique. Errores del repo visibles tal cual; ningún texto cortado a 411 dp.

**Inicio sin avatar:** se retira `Scene3DCharacter` de `HomeScene` (la escena de pueblo y el HUD quedan; el hueco del personaje se reduce o se rellena con el fondo). `Scene3DCharacter.kt` queda sin uso (apartado, con comentario de que está retirado temporalmente). Los humos Fase 1/2/3 deben seguir verdes (sus setUps ya ponen `LocalUse3DCharacter=false`; ahora Inicio ni lo monta).

**Humo nuevo `FaseMercadoSmokeTest`:** crear+completar 2 diarias (+20) → Mercado: ver las 9 tarjetas con precios/límites; comprar el Café (25 no alcanza: tras 2 diarias hay 20 → completar una tercera = 30) → «Activar hoy» → tira de efecto visible «Café activo». Capturas `mercado-*.png` legibles.

- [x] Suite completa (78 tests) y `assembleDebug` en verde con JDK 21.

### Task 3: Revisión paralela y cierre

- [x] `probador-dispositivo`: emulador Pixel_9 (instalar, recorrer Mercado nuevo y efectos con capturas) + humos; `revisor`: límites/idempotencia de usos, liquidación camping/semilla/paraguas, migración 3→4 y que el avatar 3D ya no se usa en Inicio. (Probador APTO en emulador y Robolectric; revisor APTO condicionado sin bloqueantes, menores registrados para la pasada de corrección.)
- [x] Bloqueantes corregidos, commit verificado en `desarrollo` + push. (En curso en este commit.) PR a `main` (`v0.4`, incluye también la Fase 3 si aún no se fusionó) solo tras visto bueno del usuario.
