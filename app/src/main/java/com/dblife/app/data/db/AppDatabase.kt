package com.dblife.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dblife.app.data.dao.BlackCouponDao
import com.dblife.app.data.dao.BlackItemDao
import com.dblife.app.data.dao.BlackOfferDao
import com.dblife.app.data.dao.EffectStateDao
import com.dblife.app.data.dao.InventoryDao
import com.dblife.app.data.dao.MissionCompletionDao
import com.dblife.app.data.dao.MissionDao
import com.dblife.app.data.dao.PendingConfigChangeDao
import com.dblife.app.data.dao.PeriodSettlementDao
import com.dblife.app.data.dao.PlayerDao
import com.dblife.app.data.dao.PunishmentDao
import com.dblife.app.data.dao.PurchaseLogDao
import com.dblife.app.data.dao.ResurrectionDao
import com.dblife.app.data.entity.BlackCouponEntity
import com.dblife.app.data.entity.BlackItemDefEntity
import com.dblife.app.data.entity.BlackOfferEntity
import com.dblife.app.data.entity.EffectStateEntity
import com.dblife.app.data.entity.InventoryItemEntity
import com.dblife.app.data.entity.MissionCompletionEntity
import com.dblife.app.data.entity.MissionEntity
import com.dblife.app.data.entity.PendingConfigChangeEntity
import com.dblife.app.data.entity.PendingPunishmentEntity
import com.dblife.app.data.entity.PeriodSettlementEntity
import com.dblife.app.data.entity.PlayerStateEntity
import com.dblife.app.data.entity.PunishmentDefEntity
import com.dblife.app.data.entity.PurchaseLogEntity
import com.dblife.app.data.entity.ResurrectionStateEntity

/** Base de datos Room (rediseño del Mercado, versión 4). */
@Database(
    entities = [
        PlayerStateEntity::class,
        MissionEntity::class,
        MissionCompletionEntity::class,
        PunishmentDefEntity::class,
        PendingPunishmentEntity::class,
        PeriodSettlementEntity::class,
        InventoryItemEntity::class,
        PurchaseLogEntity::class,
        ResurrectionStateEntity::class,
        PendingConfigChangeEntity::class,
        BlackItemDefEntity::class,
        BlackOfferEntity::class,
        BlackCouponEntity::class,
        EffectStateEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun missionDao(): MissionDao
    abstract fun missionCompletionDao(): MissionCompletionDao
    abstract fun punishmentDao(): PunishmentDao
    abstract fun periodSettlementDao(): PeriodSettlementDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun purchaseLogDao(): PurchaseLogDao
    abstract fun resurrectionDao(): ResurrectionDao
    abstract fun pendingConfigChangeDao(): PendingConfigChangeDao
    abstract fun blackItemDao(): BlackItemDao
    abstract fun blackOfferDao(): BlackOfferDao
    abstract fun blackCouponDao(): BlackCouponDao
    abstract fun effectStateDao(): EffectStateDao
}

/**
 * Migración explícita 1 → 2 (sin fallback destructivo: los datos de la
 * Fase 1 se conservan). Añade `player_state.setupCompleted` y
 * `missions.punishmentId`, y crea las tablas nuevas de la Fase 2. El SQL
 * de los CREATE TABLE reproduce exactamente el esquema que Room espera
 * para la v2 (Room lo valida tras migrar).
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `player_state` ADD COLUMN `setupCompleted` INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL("ALTER TABLE `missions` ADD COLUMN `punishmentId` INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `punishment_defs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_punishments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `punishmentId` INTEGER, `missionName` TEXT NOT NULL, " +
                "`punishmentName` TEXT NOT NULL, `sourceFrequency` TEXT NOT NULL, `sourcePeriodKey` TEXT NOT NULL, " +
                "`deadlineEndExclusiveEpochDay` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
                "`generatedAtEpochMs` INTEGER NOT NULL, `resolvedAtEpochMs` INTEGER)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `period_settlements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `periodKey` TEXT NOT NULL, `settledAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_period_settlements_missionId_periodKey` " +
                "ON `period_settlements` (`missionId`, `periodKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `inventory_items` (`itemKey` TEXT NOT NULL, " +
                "`quantity` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`itemKey`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `purchase_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`itemKey` TEXT NOT NULL, `pricePaid` INTEGER NOT NULL, `idempotencyKey` TEXT NOT NULL, " +
                "`purchasedAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_logs_idempotencyKey` " +
                "ON `purchase_logs` (`idempotencyKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `resurrection_state` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`iconKey` TEXT NOT NULL, `verifyType` TEXT NOT NULL, `targetQty` INTEGER NOT NULL, " +
                "`currentQty` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pending_config_changes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`kind` TEXT NOT NULL, `missionId` INTEGER, `name` TEXT, `iconKey` TEXT, `frequency` TEXT, " +
                "`targetQty` INTEGER, `punishmentId` INTEGER, `applyEpochDay` INTEGER NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL)",
        )
    }
}

/**
 * Migración explícita 2 → 3 (sin fallback destructivo: los datos de la
 * Fase 2 se conservan). Añade las columnas de capricho a
 * `pending_config_changes` (anulables, sin valor por defecto: los borradores
 * antiguos quedan con null en lo nuevo) y crea vacías las tablas del mercado
 * negro. El SQL de los CREATE TABLE reproduce exactamente el esquema que
 * Room espera para la v3 (Room lo valida tras migrar). La cadena completa
 * queda 1 → 2 → 3 en `AppContainer`.
 */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `blackItemId` INTEGER")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `priceCoins` INTEGER")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `limitType` TEXT")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_item_defs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, " +
                "`limitType` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_offers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`dateKey` TEXT NOT NULL, `blackItemId` INTEGER NOT NULL, `itemName` TEXT NOT NULL, " +
                "`iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, `limitType` TEXT NOT NULL, " +
                "`createdAtEpochMs` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_black_offers_dateKey` " +
                "ON `black_offers` (`dateKey`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `black_coupons` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`offerId` INTEGER NOT NULL, `purchaseLogId` INTEGER NOT NULL, `blackItemId` INTEGER NOT NULL, " +
                "`itemName` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `priceCoins` INTEGER NOT NULL, " +
                "`purchasedAtEpochMs` INTEGER NOT NULL, `enjoyedAtEpochMs` INTEGER)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_black_coupons_offerId` " +
                "ON `black_coupons` (`offerId`)",
        )
    }
}

/**
 * Migración explícita 3 → 4 (sin fallback destructivo: los datos de la
 * Fase 3 se conservan). Añade `pending_punishments.reduced` como última
 * columna (así queda en la entidad) y crea la tabla singleton
 * `effect_state`. El CREATE TABLE reproduce exactamente el esquema que
 * Room espera para la v4. La cadena completa queda 1 → 2 → 3 → 4.
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `pending_punishments` ADD COLUMN `reduced` INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `effect_state` (`id` INTEGER NOT NULL, " +
                "`xpBoostUntilEpochMs` INTEGER, `umbrellaArmed` INTEGER NOT NULL, " +
                "`campingRestEpochDay` INTEGER, `seedPlantedEpochDay` INTEGER, " +
                "`seedPerfectDays` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
    }
}
