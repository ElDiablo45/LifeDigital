package com.dblife.app.domain

import com.dblife.app.core.GameConfig
import java.time.LocalDate

/** Frecuencia/periodo de una misión. La clave de periodo se genera con [Periods]. */
enum class MissionFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
}

/** Cómo se verifica el cumplimiento de una misión. En la Fase 1 solo se crean MANUAL. */
enum class VerifyType {
    MANUAL,
    TIMER,
    HEALTH_CONNECT,
}

/** Definición de una misión creada por el usuario. */
data class Mission(
    val id: Long,
    val name: String,
    val iconKey: String,
    val frequency: MissionFrequency,
    val targetQty: Int,
    val verifyType: VerifyType,
    val createdAtEpochMs: Long,
    /** Reto castigo enlazado a esta misión, o null si usa el primero de la lista. */
    val punishmentId: Long? = null,
)

/** Estado del jugador (fila singleton en Room, id = 1). */
data class Player(
    val coins: Int,
    val xp: Int,
    val level: Int,
    val lives: Int,
    val streakDays: Int,
    /**
     * True cuando la configuración inicial terminó: a partir de ahí crear,
     * editar o borrar solo se puede el lunes (aplica el martes).
     */
    val setupCompleted: Boolean = false,
)

/** Reto castigo configurable por el usuario (lista reutilizable). */
data class PunishmentDef(
    val id: Long,
    val name: String,
)

/** Estado de un reto castigo generado por un periodo fallido. */
enum class PunishmentStatus {
    PENDING,
    DONE,
    ANNULLED,
    EXPIRED,
}

/**
 * Castigo generado por fallar un periodo. [deadlineEndExclusive] es el fin
 * exclusivo del plazo (ver [Periods.deadlineEndExclusive]): al llegar ese día
 * sin cumplirlo se pierde 1 vida y pasa a [PunishmentStatus.EXPIRED].
 */
data class PendingPunishment(
    val id: Long,
    val missionId: Long,
    val missionName: String,
    val punishmentName: String,
    val sourceFrequency: MissionFrequency,
    val sourcePeriodKey: String,
    val deadlineEndExclusive: LocalDate,
    val status: PunishmentStatus,
)

/** Misión de resurrección: solo avanza con 0 vidas; al completarla revive con 3. */
data class ResurrectionMission(
    val name: String,
    val iconKey: String,
    val targetQty: Int,
    val verifyType: VerifyType,
    val currentQty: Int,
) {
    val completed: Boolean
        get() = currentQty >= targetQty
}

/** Cantidad que el jugador tiene de un objeto del mercado. */
data class InventoryItem(
    val itemKey: String,
    val quantity: Int,
)

/** Objeto comprable del mercado (precios desde [GameConfig]). */
data class ShopItem(
    val key: String,
    val title: String,
    val description: String,
    val priceCoins: Int,
)

/** Catálogo del mercado de la Fase 2: escudo y frasco de vida. */
object ShopCatalog {
    const val SHIELD: String = "shield"
    const val LIFE_FLASK: String = "life_flask"

    val items: List<ShopItem> = listOf(
        ShopItem(
            key = SHIELD,
            title = "Escudo",
            description = "Anula un castigo pendiente al usarlo.",
            priceCoins = GameConfig.shieldPriceCoins,
        ),
        ShopItem(
            key = LIFE_FLASK,
            title = "Frasco de vida",
            description = "Recupera 1 vida o anula un castigo, a elegir al usarlo.",
            priceCoins = GameConfig.lifeFlaskPriceCoins,
        ),
    )

    fun item(key: String): ShopItem? = items.firstOrNull { it.key == key }
}

/** Límite de compra de un capricho del mercado negro: 1 por semana ISO o 1 por mes. */
enum class BlackLimitType {
    WEEKLY,
    MONTHLY,
}

/**
 * Capricho configurable del mercado negro (Fase 3). El precio lo fija el
 * usuario por capricho (la economía sigue apartada: no vive en [GameConfig]).
 * El límite propio es siempre 1 en el periodo de su [limitType].
 */
data class BlackItemDef(
    val id: Long,
    val name: String,
    val iconKey: String,
    val priceCoins: Int,
    val limitType: BlackLimitType,
)

/**
 * Oferta del día del mercado negro: foto del capricho al generarla (nombre,
 * icono, precio y tipo de límite), única por fecha (`UNIQUE(dateKey)` en
 * Room). No cambia en todo el día aunque cambie la configuración: la compra
 * se rige por esta foto, no por el capricho actual.
 */
data class BlackOffer(
    val id: Long,
    val dateKey: String,
    val blackItemId: Long,
    val itemName: String,
    val iconKey: String,
    val priceCoins: Int,
    val limitType: BlackLimitType,
)

/**
 * Vale de una compra del mercado negro. Pendiente hasta marcarlo disfrutado;
 * los vales no caducan y se marcan disfrutados una sola vez. [offerId] enlaza
 * con la oferta comprada (p. ej. para saber si la oferta de hoy ya se compró).
 */
data class BlackCoupon(
    val id: Long,
    val offerId: Long,
    val blackItemId: Long,
    val itemName: String,
    val iconKey: String,
    val priceCoins: Int,
    val purchasedAtEpochMs: Long,
    val enjoyedAtEpochMs: Long?,
) {
    val pending: Boolean
        get() = enjoyedAtEpochMs == null
}

/** Cuándo se aplica un cambio de configuración. */
enum class ChangeScheduling {
    /** Sin configuración inicial terminada: se aplica al instante. */
    APPLIED_IMMEDIATELY,

    /** Tras el setup, hecho en lunes: se guarda en borrador y aplica el martes. */
    SCHEDULED_TUESDAY,
}

/** Resultado de crear una misión (puede quedar programada para el martes). */
data class MissionCreateResult(
    val missionId: Long?,
    val scheduledTuesday: Boolean,
)

/** Misión del periodo actual junto con su progreso en ese periodo. */
data class MissionProgress(
    val mission: Mission,
    val periodKey: String,
    val currentQty: Int,
) {
    val completed: Boolean
        get() = currentQty >= mission.targetQty
}

/**
 * Estado mínimo que necesita [MissionCompletionPolicy] para decidir,
 * de forma pura e idempotente, si sumar progreso paga recompensa.
 */
data class MissionProgressState(
    val missionId: Long,
    val periodKey: String,
    val targetQty: Int,
    val currentQty: Int,
    val alreadyRewarded: Boolean,
)

/** Resultado de sumar progreso a una misión en un periodo. */
data class CompletionOutcome(
    val newQty: Int,
    val justCompleted: Boolean,
    val coinsAwarded: Int,
)
