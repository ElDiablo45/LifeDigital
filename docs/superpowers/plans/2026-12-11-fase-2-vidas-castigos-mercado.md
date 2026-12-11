# Fase 2 — Vidas, castigos, resurrección, mercado e inventario: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use `subagent-driven-development` o `executing-plans`. Pasos con checkbox para seguimiento.

**Goal:** Al cerrar periodos sin cumplir misiones se generan retos castigo (máx. 3 pendientes) con plazo según tipo; al vencer sin cumplir se pierde 1 vida (máx. 5); a 0 vidas los mercados se cierran y hay que resucitar (3 vidas). Mercado con escudo (40) y frasco de vida (60) e inventariousable. Edición de configuración solo el lunes→martes tras la configuración inicial.

**Economía: APARTADO por orden del usuario (2026-12-11).** No se hace el estudio `docs/ECONOMIA.md` en esta fase. Se usan los valores provisionales ya fijados en `GameConfig.kt` (recompensas 10/50/200, escudo 40, frasco 60). El estudio queda pendiente antes de cerrar precios definitivos.

**Architecture:** Mismo patrón Fase 1: dominio puro (`Periods`, reglas de plazos/límites) + repositorio Room transaccional con reloj inyectado. La liquidación de periodos (`settleElapsedPeriods`) es idempotente (tabla `period_settlements` UNIQUE) y se invoca al abrir la app y al inicio de cada mutación.

**Tech Stack:** Kotlin 2.2.21, Compose, Room 2.8.4 (BD v2 con migración 1→2), Robolectric para tests de repositorio y humo UI. Sin WorkManager/Health Connect (Fase 4).

**Spec:** `docs/PLAN.md` §3-§4 y §6 Fase 2; decisiones cerradas: máx. 3 castigos pendientes (el 4.º no se crea), plazos por tipo, edición lunes que aplica el martes.

## Global Constraints

- Paquete `com.dblife.app`, textos en español, todo local. Números solo en `core/GameConfig.kt` (provisionales, economía apartada).
- Reloj inyectable en dominio/datos; idempotencia total (ningún premio/castigo/pérdida/compra dos veces).
- Solo el agente principal commitea/pushea (`desarrollo`). Revisión `revisor` + pruebas Robolectric `probador-dispositivo` en paralelo al cerrar la fase.

---

### Task 1: Periodos completos y plazos (tests primero, `logica-juego`)

**Files:** `domain/Periods.kt` (+tests en `PeriodsTest.kt`).

**Interfaces:**
- `Periods.periodEndExclusive(start: LocalDate, frequency): LocalDate` (diaria start+1, semanal start+7, mensual start+1mes).
- `Periods.deadlineEndExclusive(start: LocalDate, frequency): LocalDate` = fin del periodo + gracia: diaria +1 día, semanal +7 días, mensual +7 días (fin exclusivo). (Ej.: diaria del lunes → deadlineEndExclusive miércoles; semanal que cierra domingo → domingo siguiente; mensual que cierra el 31 → 23:59 del día 7 del mes siguiente, i. e. exclusivo el 8.)
- `Periods.completePeriodStarts(created: LocalDate, today: LocalDate, frequency): List<LocalDate>` — inicios de periodo ya cerrados desde el periodo que contiene `created` hasta el último cerrado antes de hoy (vacío si el actual aún no cierra).

- [x] Tests: plazos diaria/semanal/mensual, varios días perdidos, semana en curso no se liquida, misión creada hoy no genera periodos cerrados. (Hecho por `logica-juego`; PeriodsTest 13 en verde.)

### Task 2: Modelos, entidades y repositorio Fase 2 (`logica-juego`)

**Files:** `domain/Models.kt`, `domain/GameRepository.kt`, `data/entity/*`, `data/dao/*`, `data/db/AppDatabase.kt` (v2 + migración 1→2), `data/repository/RoomGameRepository.kt`, tests Robolectric `data/RoomGameRepositoryFase2Test.kt`.

**Interfaces producidas para UI (exactas):**
- Modelos: `Player` gana `setupCompleted: Boolean = false`; `Mission` gana `punishmentId: Long? = null`; nuevos `PunishmentDef(id,name)`, `PendingPunishment(id, missionId, missionName, punishmentName, sourceFrequency, sourcePeriodKey, deadlineEndExclusive: LocalDate, status)`, `enum PunishmentStatus {PENDING, DONE, ANNULLED, EXPIRED}`, `ResurrectionMission(name, iconKey, targetQty, verifyType, currentQty)` con `completed`, `InventoryItem(itemKey, quantity)`, `ShopItem(key,title,description,priceCoins)` y `object ShopCatalog { const val SHIELD="shield"; const val LIFE_FLASK="life_flask"; val items }` (precios desde GameConfig), `enum ChangeScheduling {APPLIED_IMMEDIATELY, SCHEDULED_TUESDAY}`, `data class MissionCreateResult(missionId: Long?, scheduledTuesday: Boolean)`.
- `GameRepository` además de Fase 1 (`createMission` pasa a devolver `MissionCreateResult` y aceptar `punishmentId: Long? = null`):
  - `val punishments: Flow<List<PendingPunishment>>` (solo PENDING, por deadline)
  - `val punishmentDefs: Flow<List<PunishmentDef>>`
  - `val inventory: Flow<List<InventoryItem>>`
  - `val resurrection: Flow<ResurrectionMission>`
  - `suspend fun settleElapsedPeriods()`
  - `suspend fun addPunishment(name: String): Long` / `suspend fun deletePunishment(id: Long): ChangeScheduling` (add también devuelve solo id si inmediato; si programado, devuelve -1 — documentar en impl.)
  - `suspend fun completePunishment(id: Long): Boolean`
  - `suspend fun buyItem(itemKey: String): Boolean`
  - `suspend fun useShieldOnPunishment(punishmentId: Long): Boolean`
  - `suspend fun useLifeFlaskForLife(): Boolean`
  - `suspend fun useLifeFlaskOnPunishment(punishmentId: Long): Boolean`
  - `suspend fun addResurrectionProgress(delta: Int): CompletionOutcome`
  - `suspend fun saveResurrectionConfig(name: String, iconKey: String, targetQty: Int): ChangeScheduling`
  - `suspend fun updateMission(id: Long, name: String, iconKey: String, frequency: MissionFrequency, targetQty: Int, punishmentId: Long?): ChangeScheduling`
  - `suspend fun deleteMission(id: Long): ChangeScheduling`
  - `suspend fun completeInitialSetup()`

**Reglas a implementar en el repositorio (una transacción por mutación, `settle` al inicio de cada una):**
1. `settleElapsedPeriods`: (a) aplicar borradores cuyo `applyEpochDay <= today`; (b) expirar castigos PENDING con `deadlineEndExclusive <= today` (−1 vida cada uno, suelo 0); (c) por misión y cada periodo completo desde su creación: si no completado, insertar en `period_settlements` UNIQUE(missionId, periodKey); solo si el insert es nuevo se genera castigo: si su deadline ya pasó hoy → se inserta EXPIRED y −1 vida sin ocupar hueco; si hay hueco (<3 PENDING) → PENDING; si está lleno → nada (así quedó decidido). Título del castigo: el `PunishmentDef` enlazado a la misión, o el primero de la lista, o «Reto sin configurar» si no hay ninguno. Todo idempotente al repetir.
2. Compras: bloqueadas a 0 vidas; exigen monedas suficientes; decremento atómico + inventario + `purchase_logs` UNIQUE(idempotencyKey) en la misma transacción.
3. Usos: escudo/frasco-castigo exigen stock y castigo PENDING; frasco-vida exige 1..4 vidas (a 0 no resucita: manda la misión de resurrección).
4. Resurrección: progreso solo a 0 vidas; al completar → 3 vidas y progreso a 0 (lista para la próxima vez). Sin monedas.
5. Edición: si `!setupCompleted` → inmediato. Si `setupCompleted` y hoy es lunes → borrador con aplicación mañana (martes). Si `setupCompleted` y no es lunes → `IllegalStateException` con mensaje en español («solo el lunes»). `completeInitialSetup()` pone el flag (no está gated).
6. Migración 1→2 explícita (sin `fallbackToDestructiveMigration`): nuevas tablas `punishment_defs`, `pending_punishments`, `period_settlements`, `inventory_items`, `purchase_logs`, `resurrection_state`, `pending_config_changes`; columnas nuevas `player_state.setupCompleted`, `mission_entity.punishmentId`. BD v2, `exportSchema=false`.

**Tests Robolectric del repositorio (con `FakeClock`):** liquidación de diaria fallida de ayer crea castigo con deadline correcto; fallar 2 días con gracia vencida pierde vidas según ausencias; al cabo de 3 pendientes el 4.º no se crea; al expirar un castigo sin cumplir −1 vida una sola vez (repetir settle no resta otra); escudo anula y consume stock; frasco suma vida hasta máx. 5 y no resucita a 0; compra sin monedas/a 0 vidas no descuenta; resurrección a 0 completa → 3 vidas y mercados reabiertos (compra vuelve a funcionar); edición inmediata sin setup, programada en lunes tras setup (no visible hasta el martes con FakeClock avanzado), y error en miércoles tras setup.

- [x] Tests en verde + `assembleDebug`; sin tocar `ui/` ni `system/`. (RoomGameRepositoryFase2Test 18 en verde, migración 1→2 probada con BD v1 real en Robolectric; la UI Fase 1 compila pero queda por adaptar en Task 3.)

### Task 3: UI Fase 2 (`interfaz-pixel`)

**Files:** `ui/screens/HomeScreen.kt` (castigos pendientes + tarjeta de resurrección), `ui/screens/MarketScreen.kt` (sustituir placeholder: tendero, Escudo/Frasco, inventario, cerrado a 0 vidas), `ui/screens/ConfigScreen.kt` (nueva: misiones editar/borrar, retos añadir/borrar, resurrección, terminar configuración inicial, aviso de bloqueo/programación), `ui/LifeDigitalShell.kt` (4ª pestaña o acceso desde Inicio a Configuración — decidir: botón en cabecera de Inicio, sin tocar la barra de 3), `ui/screens/NewMissionDialog.kt` (selector de reto castigo opcional), test `app/src/test/.../Fase2AppSmokeTest.kt` (patrón directo por semántica de Fase 1: añadir reto, crear misión con reto, ver Mercado con precios, tarjeta de resurrección solo aparece a 0 vidas — esta última aserción solo si se puede forzar sin tocar datos del usuario en el sandbox; si no, dejarla al test de repositorio).

**Flujo:** al componer Inicio, `LaunchedEffect { repository.settleElapsedPeriods() }` una vez. Errores de edición (IllegalStateException) visibles en español. Botones de misión completada siguen deshabilitados; castigo: «Cumplido» y, si hay escudo, «Anular con escudo».

- [x] `testDebugUnitTest assembleDebug` en verde; capturas legibles (sin textos cortados nuevos: revisar chips/etiquetas anchos). (39 tests iniciales; 40/40 tras la regresión B1.)

### Task 4: Revisión paralela y cierre (agente principal + `revisor` + `probador-dispositivo`)

- [x] `revisor` (código: liquidación idempotente, vidas, gating lunes, migración) y `probador-dispositivo` (Robolectric: humos Fase 1+Fase 2 y capturas) en paralelo. (Revisor: NO APTO inicial por B1 → corregido con regresión → re-revisión APTO. Probador: Fase 1 y Fase 2 ✅ con defectos visuales menores anotados para la pasada de estilo; menores M1–M7 del revisor quedan como deuda registrada.)
- [x] Corregir bloqueantes, re-ejecutar suite, commit verificado en `desarrollo` + push. (En curso en este commit.)
- [ ] Explicar prueba manual en el Pixel 9 (misión de ayer sin hacer → castigo; esperar a que venza → −1 vida; a 0 → resurrección) y esperar visto bueno. Economía sigue apartada.
