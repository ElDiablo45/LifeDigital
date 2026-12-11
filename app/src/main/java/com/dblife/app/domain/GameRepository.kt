package com.dblife.app.domain

import kotlinx.coroutines.flow.Flow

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

    /** Misión de resurrección y su progreso actual. */
    val resurrection: Flow<ResurrectionMission>

    /**
     * Crea una misión manual (Fase 2: `verifyType = MANUAL`).
     *
     * Sin configuración inicial el alta es inmediata. Tras el setup, solo el
     * lunes y queda programada para el martes (en ese caso
     * [MissionCreateResult.missionId] es null y `scheduledTuesday` es true).
     *
     * @throws IllegalArgumentException si el nombre está vacío tras `trim`
     *         o si `targetQty < 1`. Textos de error en español.
     * @throws IllegalStateException tras el setup en cualquier día que no
     *         sea lunes.
     */
    suspend fun createMission(
        name: String,
        iconKey: String,
        frequency: MissionFrequency,
        targetQty: Int,
        punishmentId: Long? = null,
    ): MissionCreateResult

    /**
     * Suma progreso a una misión en su periodo actual, de forma idempotente:
     * la recompensa del periodo solo se paga la primera vez que se cruza
     * el objetivo, dentro de la misma transacción que persiste el progreso.
     *
     * @throws IllegalArgumentException si `delta <= 0` o la misión no existe.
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
     * programado para el martes devuelve -1 (el id real se asigna al aplicar).
     *
     * @throws IllegalStateException tras el setup fuera del lunes.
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
     * Compra un objeto del catálogo ([ShopCatalog]). Bloqueada con 0 vidas
     * y si no hay monedas suficientes: en ese caso no descuenta nada.
     *
     * @return true solo si la compra se aplicó (monedas, inventario y
     *         registro idempotente en la misma transacción).
     */
    suspend fun buyItem(itemKey: String): Boolean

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
     * @return cuándo se aplica (inmediato sin setup; martes si se hizo el lunes tras el setup).
     */
    suspend fun saveResurrectionConfig(
        name: String,
        iconKey: String,
        targetQty: Int,
    ): ChangeScheduling

    /** Edita una misión existente. @return cuándo se aplica el cambio. */
    suspend fun updateMission(
        id: Long,
        name: String,
        iconKey: String,
        frequency: MissionFrequency,
        targetQty: Int,
        punishmentId: Long?,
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
     * inmediato; programado para el martes (lunes tras el setup) devuelve -1.
     * El icono desconocido cae a la estrella por defecto, como en las misiones.
     *
     * @throws IllegalArgumentException si el nombre está vacío tras `trim`
     *         o si `priceCoins < 1`. Textos de error en español.
     * @throws IllegalStateException tras el setup en cualquier día que no
     *         sea lunes.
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
}
