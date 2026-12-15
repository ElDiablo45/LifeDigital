package com.dblife.app.domain

import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

/**
 * Contrato de juego que consume la UI.
 *
 * Implementación Room en `data/repository/RoomGameRepository`.
 * Todos los periodos se calculan con el `Clock` inyectado en la
 * implementación, nunca con el reloj del sistema. Cada mutación liquida
 * primero los periodos vencidos ([settleElapsedPeriods]) y se ejecuta en
 * una transacción: ninguna recompensa, penalización o compra se aplica
 * dos veces.
 */
interface GameRepository {

    /** Jugador actual. Emite el jugador por defecto si aún no existe fila. */
    val player: Flow<Player>

    /** Misiones con el progreso del periodo actual según el reloj inyectado. */
    val missions: Flow<List<MissionProgress>>

    /** Castigos pendientes (solo PENDING), ordenados por plazo más próximo. */
    val punishments: Flow<List<PendingPunishment>>

    /** Lista de retos castigo configurados por el usuario. */
    val punishmentDefs: Flow<List<PunishmentDef>>

    /** Objetos que tiene el jugador (solo con cantidad mayor que cero). */
    val inventory: Flow<List<InventoryItem>>

    /** Efectos de objetos del mercado en vigor (café, paraguas, camping, semilla). */
    val effects: Flow<PlayerEffects>

    /**
     * Compras de la semana ISO actual por `itemKey`, contadas desde
     * `purchase_logs` (incluye solo las claves que tienen compras esta semana).
     */
    val weeklyPurchaseCounts: Flow<Map<String, Int>>

    /**
     * Compras del mes actual por `itemKey`, contadas desde `purchase_logs`
     * (para el límite MENSUAL de los objetos propios; BD v10).
     */
    val monthlyPurchaseCounts: Flow<Map<String, Int>>

    /**
     * Catálogo visible de la Tienda (BD v10): los 9 de serie en orden de
     * catálogo seguidos de los objetos propios no borrados en orden de
     * creación. Antes el catálogo era estático y síncrono en
     * [ShopCatalog.items] (que se conserva para la serie); este Flow es la
     * fuente mixta que consume la UI.
     */
    val shopItems: Flow<List<ShopItem>>

    /**
     * Como [shopItems] pero incluyendo los propios borrados (soft delete):
     * el Inventario resuelve así título/icono/rareza/efecto de una copia
     * borrada mientras le quede stock. Sin stock la definición queda dormida.
     */
    val shopItemsIncludingDeleted: Flow<List<ShopItem>>

    /** Misión de resurrección y su progreso actual. */
    val resurrection: Flow<ResurrectionMission>

    /**
     * Crea una misión manual (Fase 2: `verifyType = MANUAL`).
     *
     * Sin configuración inicial el alta es inmediata. Tras el setup, solo el
     * [editWeekday] guardado (por defecto lunes) y queda programada para el
     * día siguiente a las 00:00 (en ese caso [MissionCreateResult.missionId]
     * es null y `scheduledTuesday` es true; nombre histórico del campo).
     *
     * @throws IllegalArgumentException si el nombre está vacío tras `trim`,
     *         si `targetQty < 1` o si una misión TIMER pide menos de 1
     *         minuto. Textos de error en español.
     * @throws IllegalStateException tras el setup en cualquier día que no
     *         sea el [editWeekday] guardado. El mensaje nombra ese día y el
     *         siguiente, en español.
     */
    suspend fun createMission(
        name: String,
        iconKey: String,
        frequency: MissionFrequency,
        targetQty: Int,
        punishmentId: Long? = null,
        verifyType: VerifyType = VerifyType.MANUAL,
        timerMinutes: Int = 0,
        healthKind: HealthKind = HealthKind.STEPS,
    ): MissionCreateResult

    /**
     * Suma progreso a una misión en su periodo actual, de forma idempotente:
     * la recompensa del periodo solo se paga la primera vez que se cruza
     * el objetivo, dentro de la misma transacción que persiste el progreso.
     *
     * @throws IllegalArgumentException si `delta <= 0`, si la misión no
     *         existe o si no es MANUAL: las de temporizador y las de
     *         Health Connect nunca se marcan a mano (antitrampas).
     */
    suspend fun addProgress(missionId: Long, delta: Int): CompletionOutcome

    /**
     * Liquida los periodos ya vencidos de cada misión (una sola vez por
     * periodo): aplica los borradores que vencían hoy o antes, expira los
     * castigos cuyo plazo llegó (−1 vida cada uno) y genera un castigo por
     * cada periodo fallido (máximo 3 pendientes; si el plazo ya venció al
     * generarlo nace expirado y resta la vida sin ocupar hueco). Repetirla
     * no aplica nada dos veces.
     */
    suspend fun settleElapsedPeriods()

    /**
     * Añade un reto castigo a la lista. Sin setup devuelve el id nuevo;
     * programado para el día siguiente devuelve -1 (el id real se asigna al
     * aplicar).
     *
     * @throws IllegalStateException tras el setup fuera del día de edición
     *         ([editWeekday]).
     */
    suspend fun addPunishment(name: String): Long

    /**
     * Borra un reto de la lista (los castigos ya generados conservan su
     * título). @return cuándo se aplica el borrado.
     */
    suspend fun deletePunishment(id: Long): ChangeScheduling

    /** Marca un castigo pendiente como cumplido. @return false si no estaba pendiente. */
    suspend fun completePunishment(id: Long): Boolean

    /**
     * Compra un objeto de serie ([ShopCatalog]) o propio por clave (propio
     * borrado: false). Bloqueada con 0 vidas, si no hay monedas suficientes
     * o si ya se alcanzó su límite del periodo actual (semanal ISO o mensual
     * según su `limitType`, contado desde `purchase_logs`): en esos casos no
     * descuenta nada.
     *
     * @return true solo si la compra se aplicó (monedas, inventario y
     *         registro idempotente en la misma transacción).
     */
    suspend fun buyItem(itemKey: String): Boolean

    // ------------------------------------------------------------------
    // Objetos propios de tienda (BD v10)
    // ------------------------------------------------------------------

    /**
     * Crea un objeto propio (`custom_<uuid>`, devuelto siempre, también si
     * queda programado: la clave ya existe como borrador y se aplica al día
     * siguiente con esa clave). Sin setup, inmediato; tras el setup, solo el
     * día de edición ([editWeekday]) y aplica al día siguiente a las 00:00,
     * como misiones/castigos/caprichos.
     * Liquidación previa: tras validar los campos (sin tocar la BD si son
     * inválidos), liquida los periodos vencidos como el resto de mutaciones.
     *
     * @throws IllegalArgumentException nombre vacío, precio < 1, límite fuera
     *         de 1..5 semanal / 1..3 mensual o icono fuera de
     *         [ShopCatalog.customIconKeys]. Textos en español.
     * @throws IllegalStateException tras el setup en un día que no sea el
     *         de edición.
     */
    suspend fun createCustomShopItem(draft: CustomShopItemDraft): String

    /**
     * Edita un objeto propio existente (solo propios: los de serie y las
     * claves inexistentes o ya borradas lanzan [IllegalArgumentException]).
     * @return cuándo se aplica (inmediato sin setup; día siguiente si se
     *         hizo el día de edición).
     */
    suspend fun updateCustomShopItem(key: String, draft: CustomShopItemDraft): ChangeScheduling

    /**
     * Borra un objeto propio con soft delete: sale de la Tienda al día
     * siguiente (o ya, sin setup), pero las copias en Inventario siguen
     * siendo usables
     * hasta agotar el stock. Los de serie no se pueden borrar.
     * @return cuándo se aplica el borrado.
     */
    suspend fun deleteCustomShopItem(key: String): ChangeScheduling

    /**
     * Activa un efecto instantáneo sin objetivo sobre el OBJETO ELEGIDO
     * ([DOUBLE_XP_TODAY], [DOUBLE_COINS_TODAY], [PLANT_SEED],
     * [PROTECT_STREAK], [REST_TOMORROW], [PROTECTED_DAY] y
     * [COMPLETE_TODAY_NO_REWARD]): consume 1 unidad de esa clave solo si el
     * efecto se aplica de verdad. Los efectos dirigidos (anular, dado,
     * reloj, botas, frasco, sacrificio) devuelven false sin consumir. Los
     * métodos dedicados de serie ([activateCoffee] y familia) delegan en la
     * misma lógica pero consumen por efecto (serie primero, luego propios).
     * [COMPLETE_TODAY_NO_REWARD] marca las diarias del periodo actual a
     * objetivo con la barrera de recompensa cerrada (`rewarded = true`
     * interno con el qty a objetivo; nunca paga: sin monedas ni XP ahora
     * ni después, tampoco si Health Connect baja y re-cruza el objetivo).
     * @return false sin stock, con clave desconocida o si el efecto ya
     *         estaba activo / no había nada que completar.
     */
    suspend fun activateItem(itemKey: String): Boolean

    /**
     * Sacrificio sobre una misión: exige que el objeto tenga efecto
     * [SACRIFICE_LIFE], stock y vidas ≥ 1; consume 1 unidad y resta 1 vida
     * en la misma transacción, y completa la misión de cualquier tipo
     * (también temporizador/salud, saltándose su verificación a propósito)
     * cobrando su recompensa normal una sola vez vía el núcleo común de
     * completado. A 0 vidas no se puede usar (no revive ni consume).
     * @return false sin stock/vidas, efecto incorrecto, misión inexistente
     *         o ya completada en el periodo.
     */
    suspend fun sacrificeCompleteMission(itemKey: String, missionId: Long): Boolean

    /**
     * Sacrificio sobre un castigo (firma dedicada, sin parámetro extra en
     * los gestos existentes): mismas exigencias que
     * [sacrificeCompleteMission], pero anula el castigo pendiente sin pagar
     * nada. Coste: 1 unidad del objeto elegido y 1 vida.
     */
    suspend fun sacrificeAnnulPunishment(itemKey: String, punishmentId: Long): Boolean

    /**
     * Usa el dado para cambiar un castigo pendiente por otro reto al azar
     * (distinto del actual), con el plazo intacto.
     * @return false sin stock, si no está pendiente o si no hay alternativa
     *         distinta en la lista; en ese caso no consume el dado.
     */
    suspend fun rerollPunishment(punishmentId: Long): Boolean

    /**
     * Usa el reloj de arena: +1 día al plazo de un castigo pendiente.
     * @return false sin stock o si no está pendiente (sin consumir).
     */
    suspend fun extendPunishment(punishmentId: Long): Boolean

    /**
     * Usa las botas ligeras: marca un castigo pendiente como reducido.
     * @return false sin stock, si no está pendiente o si ya estaba reducido
     *         (sin consumir en ese caso).
     */
    suspend fun halvePunishment(punishmentId: Long): Boolean

    /**
     * Activa el café: doble XP (no monedas) hasta el inicio de mañana.
     * @return false sin stock o si el boost ya está activo (sin consumir).
     */
    suspend fun activateCoffee(): Boolean

    /**
     * Arma el paraguas de racha: el próximo día no perfecto liquidado no
     * romperá la racha (el castigo se genera igual).
     * @return false sin stock o si ya estaba armado (sin consumir).
     */
    suspend fun armUmbrella(): Boolean

    /**
     * Reserva el día de camping para mañana: ese día las diarias no generan
     * castigo, la racha se conserva y la semilla hace pausa.
     * @return false sin stock o si ya hay una reserva (sin consumir).
     */
    suspend fun scheduleCamping(): Boolean

    /**
     * Planta la semilla misteriosa hoy: tras 3 días perfectos seguidos
     * posteriores a la planta florece y da una maceta (`flower_pot`).
     * @return false sin stock o si ya hay una planta (sin consumir).
     */
    suspend fun plantSeed(): Boolean

    /** Usa un escudo para anular un castigo pendiente. @return false sin stock o si no está pendiente. */
    suspend fun useShieldOnPunishment(punishmentId: Long): Boolean

    /**
     * Usa un frasco para recuperar 1 vida. Exige estar entre 1 y el máximo:
     * con 0 vidas no resucita (manda la misión de resurrección).
     *
     * @return false si no hay stock o las vidas no están en 1..(máx−1).
     */
    suspend fun useLifeFlaskForLife(): Boolean

    /** Usa un frasco para anular un castigo pendiente. @return false sin stock o si no está pendiente. */
    suspend fun useLifeFlaskOnPunishment(punishmentId: Long): Boolean

    /**
     * Suma progreso a la misión de resurrección (solo con 0 vidas). Al
     * completarla revive con 3 vidas y el progreso vuelve a 0, sin monedas.
     *
     * @throws IllegalArgumentException si `delta <= 0`.
     * @throws IllegalStateException si el jugador aún tiene vidas.
     */
    suspend fun addResurrectionProgress(delta: Int): CompletionOutcome

    /**
     * Guarda la configuración de la misión de resurrección.
     * @return cuándo se aplica (inmediato sin setup; día siguiente si se
     *         hizo el día de edición tras el setup).
     */
    suspend fun saveResurrectionConfig(
        name: String,
        iconKey: String,
        targetQty: Int,
    ): ChangeScheduling

    /**
     * Edita una misión existente. @return cuándo se aplica el cambio.
     * @throws IllegalArgumentException si una misión TIMER pide menos de
     *         1 minuto.
     */
    suspend fun updateMission(
        id: Long,
        name: String,
        iconKey: String,
        frequency: MissionFrequency,
        targetQty: Int,
        punishmentId: Long?,
        verifyType: VerifyType = VerifyType.MANUAL,
        timerMinutes: Int = 0,
        healthKind: HealthKind = HealthKind.STEPS,
    ): ChangeScheduling

    /** Borra una misión. @return cuándo se aplica el borrado. */
    suspend fun deleteMission(id: Long): ChangeScheduling

    /** Termina la configuración inicial (sin restricción de día). */
    suspend fun completeInitialSetup()

    // ------------------------------------------------------------------
    // Mercado negro (Fase 3)
    // ------------------------------------------------------------------

    /** Caprichos configurables del mercado negro, por id ascendente. */
    val blackItemDefs: Flow<List<BlackItemDef>>

    /**
     * Oferta de HOY según el reloj inyectado (foto del capricho al generarla).
     * Null si aún no se ha generado ([ensureTodayBlackOffer]) o si no había
     * caprichos elegibles.
     */
    val blackOffer: Flow<BlackOffer?>

    /** Vales comprados (pendientes y disfrutados), los más recientes primero. */
    val blackCoupons: Flow<List<BlackCoupon>>

    /**
     * Genera (o devuelve la ya generada) la oferta de hoy. Selección
     * determinista por fecha (SHA-256 de `dateKey` + ids elegibles ordenados,
     * módulo n) entre los caprichos cuyo límite del periodo actual (1/semana
     * ISO o 1/mes según su tipo) no está alcanzado. La oferta se persiste con
     * UNIQUE(dateKey): durante todo el día es la misma aunque cambie la
     * configuración.
     *
     * @return la oferta de hoy, o null si no hay caprichos elegibles (sin fila).
     */
    suspend fun ensureTodayBlackOffer(): BlackOffer?

    /**
     * Compra la oferta indicada en una transacción tras liquidar periodos:
     * exige que sea la oferta de hoy, no comprada hoy, vidas > 0, monedas
     * suficientes y el límite del periodo no alcanzado según el `limitType`
     * de la foto de la oferta (re-comprobado dentro de la transacción; la
     * foto manda aunque el capricho se haya editado o borrado). Descuenta
     * de forma atómica, crea el vale pendiente
     * y un registro idempotente en `purchase_logs`; repetir no cobra dos veces.
     *
     * @return true solo si la compra se aplicó.
     */
    suspend fun buyBlackOffer(offerId: Long): Boolean

    /**
     * Marca un vale como disfrutado (una sola vez; los vales no caducan).
     * @return false si el vale no existe o ya estaba disfrutado.
     */
    suspend fun markCouponEnjoyed(couponId: Long): Boolean

    /**
     * Añade un capricho al mercado negro. Sin setup devuelve el id nuevo de
     * inmediato; programado para el día siguiente (día de edición tras el
     * setup) devuelve -1.
     * El icono desconocido cae a la estrella por defecto, como en las misiones.
     *
     * @throws IllegalArgumentException si el nombre está vacío tras `trim`
     *         o si `priceCoins < 1`. Textos de error en español.
     * @throws IllegalStateException tras el setup en cualquier día que no
     *         sea el de edición.
     */
    suspend fun addBlackItem(
        name: String,
        iconKey: String,
        priceCoins: Int,
        limitType: BlackLimitType,
    ): Long

    /** Edita un capricho existente. @return cuándo se aplica el cambio. */
    suspend fun updateBlackItem(
        id: Long,
        name: String,
        iconKey: String,
        priceCoins: Int,
        limitType: BlackLimitType,
    ): ChangeScheduling

    /** Borra un capricho (las ofertas y vales ya generados conservan su foto). @return cuándo se aplica el borrado. */
    suspend fun deleteBlackItem(id: Long): ChangeScheduling

    // ------------------------------------------------------------------
    // Temporizador, Health Connect y recordatorios (Fase 4)
    // ------------------------------------------------------------------

    /** Sesiones de temporizador: primero las RUNNING, luego las recientes. */
    val timerSessions: Flow<List<TimerSession>>

    /** Recordatorios, por hora del día (y creación dentro de la misma hora). */
    val reminders: Flow<List<Reminder>>

    /**
     * Inicia el temporizador de una misión TIMER: persiste la sesión con
     * `endsAt = ahora + timerMinutes` y programa su fin en el scheduler.
     * Solo puede haber una sesión RUNNING por misión.
     *
     * @throws IllegalArgumentException si la misión no existe o no es TIMER.
     * @throws IllegalStateException si ya hay una sesión RUNNING para esa misión.
     */
    suspend fun startTimer(missionId: Long): TimerSession

    /**
     * Cancela una sesión RUNNING (deja de poder completar) y cancela su fin
     * programado. @return false si no existe o ya no estaba en curso.
     */
    suspend fun cancelTimer(sessionId: Long): Boolean

    /**
     * Completa una sesión solo si sigue RUNNING y el reloj inyectado ya
     * alcanzó `endsAt` (antes, false sin progreso). Al completar suma 1 de
     * progreso con la misma lógica idempotente de recompensa/XP que
     * [addProgress], en la misma transacción que la marca COMPLETED:
     * repetirla no paga dos veces.
     * @return true solo si esta llamada aplicó la compleción.
     */
    suspend fun completeTimerSession(sessionId: Long): Boolean

    /**
     * Sincroniza las misiones HEALTH_CONNECT con la fuente inyectada: fija
     * el progreso del periodo actual al total verificado de la fuente
     * (excluyendo registros manuales, con tope en el objetivo) y paga la
     * recompensa una sola vez al cruzar el objetivo. Sin permiso, sin
     * fuente o con la fuente vacía no cambia nada ni lanza.
     * @return el número de misiones sincronizadas.
     */
    suspend fun refreshHealthProgress(): Int

    /**
     * Crea un recordatorio (general si [missionId] es null), lo deja activo
     * y programa su próximo disparo vía [ReminderTimes] en el scheduler.
     * @return el id nuevo.
     * @throws IllegalArgumentException si la hora no está en 00:00–23:59 o
     *         la misión enlazada no existe. Textos en español.
     */
    suspend fun addReminder(missionId: Long?, timeMinutesOfDay: Int): Long

    /** Borra un recordatorio y cancela su alarma. @return false si no existía. */
    suspend fun deleteReminder(id: Long): Boolean

    /**
     * Activa o desactiva un recordatorio: al activar programa su próximo
     * disparo; al desactivar cancela su alarma.
     * @return false si el recordatorio no existe.
     */
    suspend fun setReminderEnabled(id: Long, enabled: Boolean): Boolean

    /**
     * Consume el aviso de un castigo pendiente: marca `warned` y devuelve
     * true solo la primera vez (el receiver de `system/` solo notifica si
     * devuelve true). Un castigo que ya no está pendiente no se consume.
     */
    suspend fun consumePunishmentWarning(punishmentId: Long): Boolean

    // ------------------------------------------------------------------
    // Niveles, rachas, personalización, calendario y estadísticas (Fase 5)
    // ------------------------------------------------------------------

    /**
     * Cosméticos equipados. Por defecto el atuendo inicial `rogue` sin
     * accesorio. Desde la Fase 5 las recompensas en monedas al completar
     * llevan el bonus de racha ([Levels.streakBonusPercent]) aplicado una
     * sola vez en el núcleo común de completado: el XP no se multiplica.
     */
    val cosmetics: Flow<CosmeticState>

    /**
     * Compra un cosmético del catálogo ([CosmeticCatalog]): exige nivel
     * (`player.level >= requiredLevel`), monedas suficientes, no poseerlo
     * ya y tener vidas (mercados cerrados a 0), sin límite semanal. En una
     * sola transacción descuenta, entrega 1 unidad al inventario y deja un
     * registro de compra idempotente (`cosmetic-<key>-<uuid>`); repetir la
     * compra no cobra ni duplica. La maceta `flower_pot` y el atuendo
     * inicial `rogue` no son comprables.
     * @return true solo si la compra se aplicó.
     */
    suspend fun buyCosmetic(key: String): Boolean

    /**
     * Equipa un cosmético poseído: un atuendo (`CLOTHES`) sustituye al
     * equipado y un accesorio (`ACCESSORY`) sustituye al accesorio actual.
     * La maceta `flower_pot` vale como accesorio si está en el inventario;
     * el atuendo `rogue` se posee desde el principio. Equipar lo ya
     * equipado también devuelve true (idempotente).
     * @return false si la clave no es equipable o no se posee.
     */
    suspend fun equipCosmetic(key: String): Boolean

    /**
     * Quita el accesorio equipado (solo el accesorio; el atuendo no cambia).
     * @return false si no había ningún accesorio equipado.
     */
    suspend fun unequipAccessory(): Boolean

    /**
     * Calendario de un mes (Fase 5), calculado desde misiones y completados
     * persistidos sin liquidar nada: `FUTURE` si el día es posterior a hoy;
     * `NONE` si ese día aún no había diarias creadas; `PERFECT` si todas las
     * diarias creadas en o antes de ese día tienen completado ese día con
     * cantidad ≥ objetivo; `IMPERFECT` en otro caso (incluidos días pasados
     * sin liquidar aún). Los días de camping pasados no se recuerdan como
     * tales: se valora solo lo completado, como se aceptó en el plan.
     */
    suspend fun calendarMonth(yearMonth: YearMonth): List<CalendarDay>

    /**
     * Estadísticas por misión (Fase 5) desde los completados persistidos,
     * con la misma semántica pura que `missionStatistics` de Stats.kt.
     */
    suspend fun statistics(): List<MissionStatistics>

    // ------------------------------------------------------------------
    // Imagen del personaje del usuario (BD v7)
    // ------------------------------------------------------------------

    /**
     * Ruta absoluta (almacenamiento interno) de la imagen que el usuario ha
     * colocado como personaje en Inicio, o null si no ha puesto ninguna.
     * Sin fila en `settings` todavía también emite null.
     */
    val characterImagePath: Flow<String?>

    /**
     * Guarda (upsert de la fila singleton) la ruta de la imagen del
     * personaje, o la quita si [path] es null, sin pisar el estado del
     * chequeo de actualización. Es un ajuste cosmético sin
     * efecto de juego (no crea/edita misiones, castigos, caprichos ni la
     * resurrección, así que no está sujeto al gating del día de edición) y
     * se puede cambiar cualquier día. Como las demás mutaciones de estado (p. ej.
     * [equipCosmetic]), liquida primero los periodos vencidos
     * ([settleElapsedPeriods]) y escribe en una transacción.
     */
    suspend fun setCharacterImagePath(path: String?)

    // ------------------------------------------------------------------
    // Estado del chequeo de actualización (BD v9)
    // ------------------------------------------------------------------

    /**
     * Marca de tiempo (epoch ms) del último chequeo de actualización de la
     * app, o 0 si aún no se ha hecho ninguno. Sin fila en `settings`
     * todavía también emite 0.
     */
    val lastUpdateCheckEpochMs: Flow<Long>

    /**
     * `versionCode` de la última versión que el usuario descartó con
     * «Más tarde» en el aviso de actualización, o 0 si no ha descartado
     * ninguna. Sin fila en `settings` todavía también emite 0.
     */
    val dismissedUpdateVersionCode: Flow<Int>

    /**
     * Guarda (upsert de la fila singleton) la marca del último chequeo sin
     * pisar [dismissedUpdateVersionCode] ni [characterImagePath]: si aún no
     * hay fila, se crea con la ruta a null y el descartado a 0. Es un
     * metadato sin efecto de juego (no crea/edita misiones, castigos,
     * caprichos ni la resurrección, así que no está sujeto al gating del
     * día de edición) y se puede guardar cualquier día.
     *
     * Decisión de liquidación (como en [setCharacterImagePath]): liquida
     * primero los periodos vencidos ([settleElapsedPeriods]) y escribe en
     * una transacción.
     */
    suspend fun setLastUpdateCheckEpochMs(value: Long)

    /**
     * Guarda (upsert de la fila singleton) la versión descartada sin pisar
     * [lastUpdateCheckEpochMs] ni [characterImagePath]: si aún no hay fila,
     * se crea con la ruta a null y el último chequeo a 0. Es un metadato
     * sin efecto de juego (no está sujeto al gating del día de edición) y
     * se puede guardar cualquier día.
     *
     * Decisión de liquidación (como en [setCharacterImagePath]): liquida
     * primero los periodos vencidos ([settleElapsedPeriods]) y escribe en
     * una transacción.
     */
    suspend fun setDismissedUpdateVersionCode(code: Int)

    // ------------------------------------------------------------------
    // Nombre del jugador (BD v8, configuración inicial guiada)
    // ------------------------------------------------------------------

    /**
     * Guarda el nombre con el que se llamará al jugador
     * ([Player.displayName]): recorta los espacios y persiste el nombre
     * recortado. Es un ajuste sin efecto de juego (no crea/edita misiones,
     * castigos, caprichos ni la resurrección, así que no está sujeto al
     * gating del día de edición) y se puede cambiar cualquier día; el
     * asistente de configuración inicial lo pide con `setupCompleted == false`.
     *
     * Decisión de liquidación (como en [setCharacterImagePath] y
     * `equipCosmetic`): tras validar, liquida primero los periodos vencidos
     * ([settleElapsedPeriods]) y escribe en una transacción. La validación
     * va ANTES de liquidar, como en [createMission]/[addPunishment]: si el
     * nombre queda vacío tras el recorte, lanza sin tocar la BD (ni siquiera
     * la liquidación previa llega a ejecutarse).
     *
     * @throws IllegalArgumentException si el nombre está vacío tras `trim`.
     *         Texto de error en español.
     */
    suspend fun setPlayerDisplayName(name: String)

    // ------------------------------------------------------------------
    // Día de edición configurable (BD v11)
    // ------------------------------------------------------------------

    /**
     * Día de la semana en que se pueden hacer cambios de configuración
     * tras la configuración inicial (crear/editar/borrar misiones, retos,
     * caprichos, objetos de la tienda y la misión de resurrección), en
     * numeración ISO: 1 = lunes … 7 = domingo. Lo guardado ese día se
     * aplica al día siguiente a las 00:00. Sin fila en `settings` todavía
     * emite 1 (lunes), el defecto histórico.
     */
    val editWeekday: Flow<Int>

    /**
     * Guarda (upsert de la fila singleton) el día de edición sin pisar
     * [characterImagePath] ni el estado del chequeo de actualización
     * ([lastUpdateCheckEpochMs] / [dismissedUpdateVersionCode]): si aún no
     * hay fila, se crea con la ruta a null y el chequeo a cero. Es un
     * meta-ajuste: se aplica al momento, sin restricción de día (no está
     * sujeto a la programación del propio día de edición) y se puede
     * guardar cualquier día.
     *
     * Decisión de liquidación (como en [setCharacterImagePath] y
     * [setDismissedUpdateVersionCode]): tras validar, liquida primero los
     * periodos vencidos ([settleElapsedPeriods]) y escribe en una
     * transacción. La validación va ANTES de liquidar, como en
     * [setPlayerDisplayName]: si el valor está fuera de rango, lanza sin
     * tocar la BD (ni siquiera la liquidación previa llega a ejecutarse).
     *
     * @throws IllegalArgumentException si [weekday] está fuera de 1..7.
     *         Texto de error en español.
     */
    suspend fun setEditWeekday(weekday: Int)
}
