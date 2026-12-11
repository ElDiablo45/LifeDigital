# Fase 3 — Mercado negro y límites semanales/mensuales: plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use `subagent-driven-development` o `executing-plans`. Pasos con checkbox para seguimiento.

**Goal:** Caprichos configurables por el usuario con oferta diaria determinista (sin re-tiro), límite propio 1/semana o 1/mes, compra con monedas que deja un vale hasta marcarlo disfrutado. Los mercados siguen cerrados a 0 vidas.

**Economía: sigue APARTADA** (decisión del usuario). Los precios de los caprichos los fija el usuario por capricho; el resto de números siguen provisionales en `GameConfig.kt`.

**Architecture:** Mismo patrón: dominio (`BlackMarketService`-equivalente dentro del repositorio Room, selección determinista por fecha) + BD v3 (migración 2→3) + UI en la pestaña Mercado negro y sección en Configuración con el mismo gating lunes→martes de la Fase 2.

**Spec:** `docs/PLAN.md` §3-§4 (mercado negro) y §6 Fase 3; decisiones cerradas en Fase 2 (gating, plazos, máx. vidas).

## Global Constraints

- Paquete `com.dblife.app`, textos en español, todo local, sin red. Reloj inyectable; compra/oferta idempotentes (ningún cobro dos veces, ninguna oferta cambia en el día).
- Solo el agente principal commitea/pushea (`desarrollo`). Al cerrar: `revisor` + `probador-dispositivo` (emulador Pixel_9 y/o Robolectric) en paralelo.

---

### Task 1: Dominio y Room del mercado negro (`logica-juego`)

**Files:** `domain/Models.kt`, `domain/GameRepository.kt`, `data/entity/*` (nuevas), `data/dao/*`, `data/db/AppDatabase.kt` (v3 + `MIGRATION_2_3`), `data/repository/RoomGameRepository.kt`, tests `RoomGameRepositoryFase2Test` ampliado o nuevo `RoomGameRepositoryFase3Test.kt` (Robolectric + FakeClock).

**Interfaces producidas (exactas):**
- `enum class BlackLimitType { WEEKLY, MONTHLY }`
- `data class BlackItemDef(id, name, iconKey, priceCoins, limitType)`
- `data class BlackOffer(id, dateKey, blackItemId, itemName, iconKey, priceCoins)` (foto del capricho al generarla)
- `data class BlackCoupon(id, blackItemId, itemName, iconKey, priceCoins, purchasedAtEpochMs, enjoyedAtEpochMs: Long?)` con `val pending get() = enjoyedAtEpochMs == null`
- `GameRepository` además:
  - `val blackItemDefs: Flow<List<BlackItemDef>>`
  - `val blackOffer: Flow<BlackOffer?>` (oferta de HOY según el reloj; null si no se ha generado o no hay elegibles)
  - `val blackCoupons: Flow<List<BlackCoupon>>`
  - `suspend fun ensureTodayBlackOffer(): BlackOffer?`
  - `suspend fun buyBlackOffer(offerId: Long): Boolean`
  - `suspend fun markCouponEnjoyed(couponId: Long): Boolean`
  - `suspend fun addBlackItem(name: String, iconKey: String, priceCoins: Int, limitType: BlackLimitType): Long` (-1 si programado para el martes, como `addPunishment`)
  - `suspend fun updateBlackItem(id: Long, name: String, iconKey: String, priceCoins: Int, limitType: BlackLimitType): ChangeScheduling`
  - `suspend fun deleteBlackItem(id: Long): ChangeScheduling`

**Reglas:**
1. Oferta diaria: al generar, elegibles = caprichos cuyo límite del periodo actual (semana ISO o mes según su `limitType`) no está alcanzado (compras de ese capricho en el periodo < 1). Selección determinista: orden por id y semilla estable = hash de `dateKey + ':' + ids elegibles` (p. ej. SHA-256, módulo n). Se persiste en `black_offers` UNIQUE(dateKey) con foto de nombre/icono/precio: durante todo el día es la misma aunque se cierre la app o cambie la configuración. Sin elegibles → null (sin fila).
2. Compra (`buyBlackOffer`): una transacción con settle previo; exige oferta de hoy, no comprada hoy (UNIQUE por oferta/fecha en el registro de compra), vidas > 0, monedas suficientes, límite del periodo no alcanzado (recomprobar dentro de la tx). Descuenta atómico, crea vale `black_coupons` pendiente y registro en `purchase_logs` con clave única. Nada de doble cobro.
3. Vales: `markCouponEnjoyed` pasa `enjoyedAtEpochMs` una sola vez (repetir no duplica). Los vales no caducan.
4. Configuración con el mismo gating de Fase 2: sin setup inmediato; lunes tras setup → borrador para el martes (`pending_config_changes` nuevos kinds `ADD_BLACK_ITEM/UPDATE_BLACK_ITEM/DELETE_BLACK_ITEM` con columnas `priceCoins`/`limitType`); otro día → `IllegalStateException` en español. Validación: nombre no vacío, precio >= 1, icono del catálogo conocido o fallback estrella (como misiones).
5. BD v3: tablas `black_item_defs`, `black_offers`, `black_coupons`; columnas nuevas en `pending_config_changes` (`priceCoins`, `limitType`). Migración 2→3 explícita; cadena 1→2→3 registrada en `AppContainer`.

**Tests (Robolectric + FakeClock):** oferta estable todo el día (mismo id al regenerar y con otro repo sobre la misma BD); sin caprichos → null; compra descuenta una vez y deja vale pendiente; segundo intento el mismo día no cobra; marcar disfrutado; límite semanal (comprado el lunes → martes sale otro/no sale ese; la semana siguiente vuelve a ser elegible); límite mensual (comprado el 1 → excluido el resto del mes aunque cambie de semana; el mes siguiente vuelve); compra sin monedas o a 0 vidas no descuenta; precio/nombre inválidos lanzan; gating (miércoles tras setup error; lunes programa y el martes con reloj avanzado el capricho aparece); migración 1→3 y 2→3 conservan datos.

- [x] Tests en verde + `assembleDebug`; sin tocar `ui/`. (16 tests Fase 3 nuevos; migraciones 1→3 y 2→3 probadas con ficheros reales; `BlackCoupon.offerId` expuesto para la UI.)

### Task 2: UI del Mercado negro y los caprichos (`interfaz-pixel`)

**Files:** `ui/screens/BlackMarketScreen.kt` (nueva, sustituye el placeholder), `ui/screens/PlaceholderScreens.kt` (queda solo lo que siga siendo placeholder o se borra el de negro), `ui/screens/ConfigScreen.kt` (sección «Caprichos del mercado negro»), `ui/LifeDigitalShell.kt` si hace falta pasar el repositorio, test `Fase3AppSmokeTest.kt` (Robolectric, patrón directo por semántica de Fase 1/2, respiración apagada; Y en emulador si el probador lo prefiere, que valide en manual).

**Pantalla Mercado negro:**
- Fondo/tendero oscuro reutilizando lo existente; al abrir, `LaunchedEffect { repository.ensureTodayBlackOffer() }`.
- Sin oferta hoy: texto «Hoy no hay capricho» + motivo genérico («No hay caprichos configurados o todos alcanzaron su límite» según `blackItemDefs` vacío o no — sin prometer funcionalidad falsa).
- Con oferta: tarjeta con icono pixel, nombre, precio («X monedas»), texto «Oferta de hoy · Cambia cada día, no se puede elegir otra», botón «Comprar» (deshabilitado sin monedas, a 0 vidas —con cartel «Cerrado hasta resucitar»—, en compra en curso, o si ya se compró hoy → «Comprado hoy»).
- Sección «Mis vales»: vales pendientes con nombre/precio/fecha y botón «Marcar disfrutado»; disfrutados con marca «Disfrutado» (sin botón). Mensajes de error del repo visibles en español.

**Configuración — sección «Caprichos del mercado negro»:**
- Formulario inline: campo «Nombre del capricho», campo numérico «Precio en monedas», selector de límite con dos opciones «1 por semana» / «1 por mes», selector de icono del catálogo existente (rejilla 2 columnas); botón «Añadir capricho» deshabilitado sin nombre o con precio inválido (< 1). Lista de caprichos con nombre, precio y límite; «Editar» abre diálogo con los mismos campos («Guardar») y «Borrar» por fila. Resultados programados martestextuales como en el resto de Configuración; errores de gating visibles tal cual.

**Humo Robolectric Fase 3:** configurar un capricho «PRUEBA hamburguesa» precio 5 semanal desde Configuración → crear y completar una diaria (+10) → pestaña Mercado negro: ver oferta, Comprar habilitado → comprar → vale pendiente visible y botón en «Comprado hoy» → «Marcar disfrutado» → vale como disfrutado. Capturas `fase3-*.png` legibles y sin textos cortados nuevos.

- [x] Suite completa en verde (Fase 1 + Fase 2 + Fase 3 humos) y `assembleDebug`. (58 tests; F3-m1/F3-m2 corregidos tras el revisor; Back de Configuración vuelve a Inicio.)

### Task 3: Revisión paralela y cierre

- [x] `probador-dispositivo`: emulador Pixel_9 (instalar APK actual, recorrer Mercado negro y vales con capturas) + humos Robolectric; `revisor`: determinismo/idempotencia de oferta, límites por periodo, gating y migración, en estático en paralelo (sin Gradle simultáneo). (Probador APTO en emulador y Robolectric; revisor APTO condicionado sin bloqueantes, F3-m1/F3-m2 corregidos.)
- [x] Corregir bloqueantes, suite verde, commit verificado en `desarrollo` + push. (En curso en este commit.)
