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
    /**
     * Fase 4: duración en minutos del temporizador (solo si
     * [verifyType] es TIMER; 0 en el resto).
     */
    val timerMinutes: Int = 0,
    /** Fase 4: qué lee una misión HEALTH_CONNECT (pasos por defecto). */
    val healthKind: HealthKind = HealthKind.STEPS,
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
     * editar o borrar solo se puede el día de edición guardado (por defecto
     * lunes; lo guardado aplica al día siguiente a las 00:00).
     */
    val setupCompleted: Boolean = false,
    /**
     * Nombre con el que el jugador quiere ser llamado (configuración inicial
     * guiada, BD v8). Vacío en partidas anteriores a esta actualización y
     * hasta que se completa el paso del nombre en el asistente.
     */
    val displayName: String = "",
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
    /** Botas ligeras usadas: el reto quedó reducido a la mitad (se cumple igual). */
    val reduced: Boolean = false,
    /**
     * Fase 4: el aviso de «castigo a punto de vencer» ya se consumió. Lo marca
     * `consumePunishmentWarning` la primera vez; en la liquidación, un aviso
     * inmediato (faltan ≤ 24 h) también queda consumido al programarlo.
     */
    val warned: Boolean = false,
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

/** Rareza de un objeto de tienda (etiquetas cerradas del spec §1/§3). */
enum class ShopRarity {
    BASICO,
    COMUN,
    RARA,
    EPICA,
    LEGENDARIA,
}

/**
 * Efecto reutilizable de un objeto de tienda (catálogo cerrado del spec §2):
 * los 9 de serie se redefinen con su tipo equivalente y los objetos propios
 * eligen uno de estos 13. Ningún efecto nuevo es programable por el usuario.
 */
enum class ShopEffectType {
    REROLL_PUNISHMENT,
    EXTEND_DEADLINE_24H,
    DOUBLE_XP_TODAY,
    HALVE_PUNISHMENT,
    PLANT_SEED,
    ANNUL_PUNISHMENT,
    PROTECT_STREAK,
    LIFE_OR_ANNUL,
    REST_TOMORROW,
    DOUBLE_COINS_TODAY,
    PROTECTED_DAY,
    COMPLETE_TODAY_NO_REWARD,
    SACRIFICE_LIFE,
}

/**
 * Objeto comprable del mercado. [weeklyLimit] se conserva por compatibilidad
 * con la UI actual: en los de serie y en los propios semanales es el límite
 * semanal ISO; en los propios mensuales refleja [limitCount], pero la compra
 * manda con [limitType]/[limitCount] (mensual). Escudo y frasco conservan su
 * precio de [GameConfig]; los propios fijan precio y límite en su borrador.
 */
data class ShopItem(
    val key: String,
    val title: String,
    val description: String,
    val priceCoins: Int,
    val weeklyLimit: Int,
    val iconKey: String,
    val rarity: ShopRarity,
    val effectType: ShopEffectType,
    val limitType: BlackLimitType = BlackLimitType.WEEKLY,
    val limitCount: Int = weeklyLimit,
)

/**
 * Borrador de un objeto propio de tienda (BD v10): nombre, descripción,
 * precio, límite semanal (1..5) o mensual (1..3), rareza, icono de la galería
 * cerrada ([ShopCatalog.customIconKeys]) y efecto del catálogo cerrado.
 */
data class CustomShopItemDraft(
    val title: String,
    val description: String,
    val priceCoins: Int,
    val limitType: BlackLimitType,
    val limitCount: Int,
    val rarity: ShopRarity,
    val iconKey: String,
    val effectType: ShopEffectType,
)

/**
 * Estado de los efectos de objetos del mercado (fila singleton en Room).
 * [xpBoostUntilEpochMs] es el fin del café (sin efecto una vez pasado);
 * [campingRestEpochDay] y [seedPlantedEpochDay] son días epoch.
 */
data class PlayerEffects(
    val xpBoostUntilEpochMs: Long? = null,
    val umbrellaArmed: Boolean = false,
    val campingRestEpochDay: Long? = null,
    val seedPlantedEpochDay: Long? = null,
    val seedPerfectDays: Int = 0,
    /** BD v10: fin del doble de monedas (hasta el fin del día de activación). */
    val coinsBoostUntilEpochMs: Long? = null,
    /** BD v10: día epoch protegido hoy (sin castigo ni caída de racha al liquidar). */
    val protectedEpochDay: Long? = null,
)

/** Catálogo del mercado: los 9 objetos del rediseño, en este orden. */
object ShopCatalog {
    const val DICE: String = "dice"
    const val HOURGLASS: String = "hourglass"
    const val COFFEE: String = "coffee"
    const val LIGHT_BOOTS: String = "light_boots"
    const val MYSTERY_SEED: String = "mystery_seed"
    const val SHIELD: String = "shield"
    const val STREAK_UMBRELLA: String = "streak_umbrella"
    const val LIFE_FLASK: String = "life_flask"
    const val CAMPING_DAY: String = "camping_day"

    /** Adorno que da la semilla al florecer. Sin uso y no comprable. */
    const val FLOWER_POT: String = "flower_pot"

    val items: List<ShopItem> = listOf(
        ShopItem(
            key = DICE,
            title = "Dado del destino",
            description = "Cambia un castigo pendiente por otro al azar de tu lista.",
            priceCoins = 15,
            weeklyLimit = 2,
            iconKey = DICE,
            rarity = ShopRarity.BASICO,
            effectType = ShopEffectType.REROLL_PUNISHMENT,
        ),
        ShopItem(
            key = HOURGLASS,
            title = "Reloj de arena",
            description = "Añade 24 horas al plazo de un castigo pendiente.",
            priceCoins = 20,
            weeklyLimit = 2,
            iconKey = HOURGLASS,
            rarity = ShopRarity.BASICO,
            effectType = ShopEffectType.EXTEND_DEADLINE_24H,
        ),
        ShopItem(
            key = COFFEE,
            title = "Café del granjero",
            description = "Doble de experiencia hasta el fin del día de activación.",
            priceCoins = 25,
            weeklyLimit = 2,
            iconKey = COFFEE,
            rarity = ShopRarity.COMUN,
            effectType = ShopEffectType.DOUBLE_XP_TODAY,
        ),
        ShopItem(
            key = LIGHT_BOOTS,
            title = "Botas ligeras",
            description = "Reduce un castigo a la mitad: se marca reducido.",
            priceCoins = 25,
            weeklyLimit = 2,
            iconKey = LIGHT_BOOTS,
            rarity = ShopRarity.COMUN,
            effectType = ShopEffectType.HALVE_PUNISHMENT,
        ),
        ShopItem(
            key = MYSTERY_SEED,
            title = "Semilla misteriosa",
            description = "Plántala y consigue una maceta tras 3 días perfectos seguidos.",
            priceCoins = 35,
            weeklyLimit = 1,
            iconKey = MYSTERY_SEED,
            rarity = ShopRarity.RARA,
            effectType = ShopEffectType.PLANT_SEED,
        ),
        ShopItem(
            key = SHIELD,
            title = "Escudo",
            description = "Anula un castigo pendiente al usarlo.",
            priceCoins = GameConfig.shieldPriceCoins,
            weeklyLimit = 2,
            iconKey = SHIELD,
            rarity = ShopRarity.RARA,
            effectType = ShopEffectType.ANNUL_PUNISHMENT,
        ),
        ShopItem(
            key = STREAK_UMBRELLA,
            title = "Paraguas de racha",
            description = "El próximo día no perfecto no romperá tu racha.",
            priceCoins = 50,
            weeklyLimit = 1,
            iconKey = STREAK_UMBRELLA,
            rarity = ShopRarity.EPICA,
            effectType = ShopEffectType.PROTECT_STREAK,
        ),
        ShopItem(
            key = LIFE_FLASK,
            title = "Frasco de vida",
            description = "Recupera 1 vida o anula un castigo, a elegir al usarlo.",
            priceCoins = GameConfig.lifeFlaskPriceCoins,
            weeklyLimit = 2,
            iconKey = LIFE_FLASK,
            rarity = ShopRarity.EPICA,
            effectType = ShopEffectType.LIFE_OR_ANNUL,
        ),
        ShopItem(
            key = CAMPING_DAY,
            title = "Día de acampada",
            description = "Reserva mañana de descanso: sin castigos ese día y la racha se conserva.",
            priceCoins = 80,
            weeklyLimit = 1,
            iconKey = CAMPING_DAY,
            rarity = ShopRarity.LEGENDARIA,
            effectType = ShopEffectType.REST_TOMORROW,
        ),
    )

    fun item(key: String): ShopItem? = items.firstOrNull { it.key == key }

    /**
     * Galería cerrada de iconos para objetos propios: los de misión, los de
     * serie y los Lucide previstos para la galería de la UI. El repositorio
     * rechaza cualquier otra clave (la UI solo ofrece estas).
     */
    val customIconKeys: Set<String> = setOf(
        "leaf", "water", "book", "walk", "heart", "star", "sun", "moon",
        DICE, HOURGLASS, COFFEE, LIGHT_BOOTS, MYSTERY_SEED, SHIELD,
        STREAK_UMBRELLA, LIFE_FLASK, CAMPING_DAY, FLOWER_POT,
        "gem", "sparkles", "sword", "key", "gift",
    )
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

    /**
     * Tras el setup, hecho el día de edición: se guarda en borrador y aplica
     * al día siguiente. Nombre histórico (el día siguiente ya no es siempre
     * martes: depende del día de edición guardado).
     */
    SCHEDULED_TUESDAY,
}

/** Resultado de crear una misión (puede quedar programada para el día siguiente). */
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

/** Hueco cosmético que ocupa una prenda o accesorio (Fase 5). */
enum class CosmeticSlot {
    CLOTHES,
    ACCESSORY,
}

/**
 * Cosmético comprable/equipable (Fase 5): precios y niveles provisionales
 * (economía apartada) fijados en [CosmeticCatalog]. La ropa lleva además
 * [modelAsset] (modelo glTF del avatar); los accesorios no tienen modelo
 * propio y su [iconKey] coincide con su [key].
 */
data class CosmeticDef(
    val key: String,
    val title: String,
    val description: String,
    val priceCoins: Int,
    val requiredLevel: Int,
    val slot: CosmeticSlot,
    val iconKey: String,
    val modelAsset: String?,
)

/**
 * Catálogo cosmético de la Fase 5. No forma parte del Mercado semanal: sus
 * compras no tienen límite semanal y exigen nivel. El atuendo `rogue` es el
 * inicial (precio 0, se posee desde el principio). La maceta `flower_pot`
 * de la semilla misteriosa no está entre los comprables, pero sí es
 * equipable como accesorio si está en el inventario (ver [equippableDef]).
 */
object CosmeticCatalog {
    const val ROGUE: String = "rogue"
    const val KNIGHT: String = "knight"
    const val BARBARIAN: String = "barbarian"
    const val MAGE: String = "mage"
    const val BACKPACK: String = "backpack"
    const val HAT: String = "hat"

    val items: List<CosmeticDef> = listOf(
        CosmeticDef(
            key = ROGUE,
            title = "Pícaro",
            description = "El atuendo con el que empiezas: sencillo, rápido y ya tuyo.",
            priceCoins = 0,
            requiredLevel = 1,
            slot = CosmeticSlot.CLOTHES,
            iconKey = ROGUE,
            modelAsset = "models/Rogue.glb",
        ),
        CosmeticDef(
            key = KNIGHT,
            title = "Caballero",
            description = "Armadura y capa de caballero para patrullar el pueblo.",
            priceCoins = 150,
            requiredLevel = 3,
            slot = CosmeticSlot.CLOTHES,
            iconKey = KNIGHT,
            modelAsset = "models/Knight.glb",
        ),
        CosmeticDef(
            key = BARBARIAN,
            title = "Bárbaro",
            description = "Pieles y músculos: ropa de bárbaro para los días de esfuerzo.",
            priceCoins = 250,
            requiredLevel = 4,
            slot = CosmeticSlot.CLOTHES,
            iconKey = BARBARIAN,
            modelAsset = "models/Barbarian.glb",
        ),
        CosmeticDef(
            key = MAGE,
            title = "Mago",
            description = "Túnica y sombrero de mago para misiones de mucha cabeza.",
            priceCoins = 350,
            requiredLevel = 5,
            slot = CosmeticSlot.CLOTHES,
            iconKey = MAGE,
            modelAsset = "models/Mage.glb",
        ),
        CosmeticDef(
            key = BACKPACK,
            title = "Mochila",
            description = "Mochila de explorador para llevar las semillas y el almuerzo.",
            priceCoins = 80,
            requiredLevel = 2,
            slot = CosmeticSlot.ACCESSORY,
            iconKey = BACKPACK,
            modelAsset = null,
        ),
        CosmeticDef(
            key = HAT,
            title = "Sombrero de explorador",
            description = "Sombrero de explorador para caminar bajo el sol del pueblo.",
            priceCoins = 200,
            requiredLevel = 4,
            slot = CosmeticSlot.ACCESSORY,
            iconKey = HAT,
            modelAsset = null,
        ),
    )

    /** Cosméticos que se pueden comprar (todos menos el atuendo inicial `rogue`). */
    val purchasableItems: List<CosmeticDef> = items.filter { it.priceCoins > 0 }

    /** Ficha de la maceta de la semilla: no comprable, pero equipable como accesorio. */
    val flowerPotDef: CosmeticDef = CosmeticDef(
        key = ShopCatalog.FLOWER_POT,
        title = "Maceta",
        description = "La maceta que floreció de tu semilla misteriosa.",
        priceCoins = 0,
        requiredLevel = 1,
        slot = CosmeticSlot.ACCESSORY,
        iconKey = ShopCatalog.FLOWER_POT,
        modelAsset = null,
    )

    fun item(key: String): CosmeticDef? = items.firstOrNull { it.key == key }

    /** Definición equipable de una clave: el catálogo o, si toca, la maceta de la semilla. */
    fun equippableDef(key: String): CosmeticDef? =
        item(key) ?: if (key == ShopCatalog.FLOWER_POT) flowerPotDef else null

    /** Hueco que ocupa una clave equipable (la maceta cuenta como accesorio), o null. */
    fun slotFor(key: String): CosmeticSlot? = equippableDef(key)?.slot
}

/** Personalización equipada del jugador (Fase 5; fila singleton en Room). */
data class CosmeticState(
    val equippedClothes: String = CosmeticCatalog.ROGUE,
    val equippedAccessory: String? = null,
)

/** Cómo se pinta un día en el calendario de la Fase 5. */
enum class DayKind {
    /** Todas las diarias creadas en/antes de ese día, completadas ese día. */
    PERFECT,

    /** Había diarias ese día y no se completaron todas (incluidos días sin liquidar aún). */
    IMPERFECT,

    /** Todavía no había ninguna diaria creada en o antes de ese día. */
    NONE,

    /** Día posterior a hoy. */
    FUTURE,
}

/** Un día del calendario mensual con su valoración. */
data class CalendarDay(
    val date: LocalDate,
    val kind: DayKind,
)

/**
 * Registro mínimo de completado que necesita [missionStatistics]: una fila
 * por periodo ya recompensado o no, con su [periodKey] en el formato de
 * [Periods] según la frecuencia de la misión.
 */
data class CompletionRecord(
    val missionId: Long,
    val periodKey: String,
    val rewarded: Boolean,
)

/**
 * Estadística por misión (Fase 5): totales y rachas por periodos
 * consecutivos completados según la frecuencia de la misión (ver
 * [missionStatistics] en Stats.kt).
 */
data class MissionStatistics(
    val missionId: Long,
    val missionName: String,
    val frequency: MissionFrequency,
    val totalCompletions: Int,
    val currentStreakPeriods: Int,
    val bestStreakPeriods: Int,
    val lastCompletedPeriodKey: String?,
)

/** Resultado de sumar progreso a una misión en un periodo. */
data class CompletionOutcome(
    val newQty: Int,
    val justCompleted: Boolean,
    val coinsAwarded: Int,
    /** XP sumado en esta llamada (0 si no se acaba de completar). */
    val xpAwarded: Int = 0,
)
