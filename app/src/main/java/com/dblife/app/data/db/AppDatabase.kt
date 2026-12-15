package com.dblife.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dblife.app.data.dao.AppSettingsDao
import com.dblife.app.data.dao.BlackCouponDao
import com.dblife.app.data.dao.BlackItemDao
import com.dblife.app.data.dao.BlackOfferDao
import com.dblife.app.data.dao.CosmeticStateDao
import com.dblife.app.data.dao.EffectStateDao
import com.dblife.app.data.dao.InventoryDao
import com.dblife.app.data.dao.MissionCompletionDao
import com.dblife.app.data.dao.MissionDao
import com.dblife.app.data.dao.PendingConfigChangeDao
import com.dblife.app.data.dao.PeriodSettlementDao
import com.dblife.app.data.dao.PlayerDao
import com.dblife.app.data.dao.PunishmentDao
import com.dblife.app.data.dao.PurchaseLogDao
import com.dblife.app.data.dao.ReminderDao
import com.dblife.app.data.dao.ResurrectionDao
import com.dblife.app.data.dao.ShopItemDefDao
import com.dblife.app.data.dao.TimerSessionDao
import com.dblife.app.data.entity.AppSettingsEntity
import com.dblife.app.data.entity.BlackCouponEntity
import com.dblife.app.data.entity.BlackItemDefEntity
import com.dblife.app.data.entity.BlackOfferEntity
import com.dblife.app.data.entity.CosmeticStateEntity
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
import com.dblife.app.data.entity.ReminderEntity
import com.dblife.app.data.entity.ResurrectionStateEntity
import com.dblife.app.data.entity.ShopItemDefEntity
import com.dblife.app.data.entity.TimerSessionEntity

/**
 * Base de datos Room (v11: día de edición configurable `settings.editWeekday`;
 * la v10 añadió objetos propios de tienda en `shop_item_defs`, efectos
 * `coinsBoostUntilEpochMs`/`protectedEpochDay` en `effect_state` y borradores
 * de objetos propios en `pending_config_changes`; la v9 añadió el estado del
 * chequeo de actualización en `settings`; la v8, el nombre del jugador en
 * `player_state.displayName`).
 */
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
        TimerSessionEntity::class,
        ReminderEntity::class,
        CosmeticStateEntity::class,
        AppSettingsEntity::class,
        ShopItemDefEntity::class,
    ],
    version = 11,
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
    abstract fun timerSessionDao(): TimerSessionDao
    abstract fun reminderDao(): ReminderDao
    abstract fun cosmeticStateDao(): CosmeticStateDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun shopItemDefDao(): ShopItemDefDao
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

/**
 * Migración explícita 4 → 5 (sin fallback destructivo: los datos de la
 * Fase 4/rediseño se conservan). Añade las columnas de la Fase 4 al final
 * de sus tablas (así quedan en las entidades): `timerMinutes` y
 * `healthKind` en `missions`, `warned` y `warningScheduled` en
 * `pending_punishments`, y las equivalentes anulables en
 * `pending_config_changes` (los borradores antiguos quedan con null en
 * lo nuevo). Crea vacías `timer_sessions` y `reminders`. Room valida el
 * esquema tras migrar. La cadena completa queda 1 → 2 → 3 → 4 → 5.
 */
val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `missions` ADD COLUMN `timerMinutes` INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL(
            "ALTER TABLE `missions` ADD COLUMN `healthKind` TEXT NOT NULL DEFAULT 'STEPS'",
        )
        db.execSQL(
            "ALTER TABLE `pending_punishments` ADD COLUMN `warned` INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL(
            "ALTER TABLE `pending_punishments` ADD COLUMN `warningScheduled` INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `verifyType` TEXT")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `timerMinutes` INTEGER")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `healthKind` TEXT")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `timer_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER NOT NULL, `startedAtEpochMs` INTEGER NOT NULL, " +
                "`endsAtEpochMs` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
                "`endsAtElapsedRealtimeMs` INTEGER NOT NULL, `bootCount` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`missionId` INTEGER, `timeMinutesOfDay` INTEGER NOT NULL, " +
                "`enabled` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)",
        )
    }
}

/**
 * Migración explícita 5 → 6 (sin fallback destructivo: los datos de la
 * Fase 4 se conservan). Crea vacía la tabla singleton `cosmetic_state` con
 * el atuendo inicial `rogue` por defecto y sin accesorio. El CREATE TABLE
 * reproduce exactamente el esquema que Room espera para la v6. La cadena
 * completa queda 1 → 2 → 3 → 4 → 5 → 6 → 7.
 */
val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cosmetic_state` (`id` INTEGER NOT NULL, " +
                "`equippedClothes` TEXT NOT NULL DEFAULT 'rogue', " +
                "`equippedAccessory` TEXT, PRIMARY KEY(`id`))",
        )
    }
}

/**
 * Migración explícita 6 → 7 (sin fallback destructivo: los datos previos se
 * conservan). Crea vacía la tabla singleton `settings` con la ruta de la
 * imagen del personaje (`characterImagePath`, null hasta que el usuario
 * coloque una imagen o la fila se cree al guardar). El CREATE TABLE
 * reproduce exactamente el esquema que Room espera para la v7. La cadena
 * completa queda 1 → 2 → 3 → 4 → 5 → 6 → 7.
 */
val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `settings` (`id` INTEGER NOT NULL, " +
                "`characterImagePath` TEXT, PRIMARY KEY(`id`))",
        )
    }
}

/**
 * Migración explícita 7 → 8 (sin fallback destructivo: los datos previos se
 * conservan). Añade `player_state.displayName` como última columna (así
 * queda en la entidad), TEXT NOT NULL con defecto `''`: las partidas
 * anteriores quedan con el nombre vacío hasta que el asistente de
 * configuración inicial lo rellene. Room valida el esquema tras migrar.
 * La cadena completa queda 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8.
 */
val MIGRATION_7_8: Migration = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `player_state` ADD COLUMN `displayName` TEXT NOT NULL DEFAULT ''",
        )
    }
}

/**
 * Migración explícita 8 → 9 (sin fallback destructivo: los datos previos se
 * conservan). Añade al final de `settings` (así quedan en la entidad) las
 * columnas del chequeo de actualización, INTEGER NOT NULL con defecto `0`:
 * `lastUpdateCheckEpochMs` (último chequeo; 0 = nunca) y
 * `dismissedUpdateVersionCode` (versión descartada con «Más tarde»; 0 =
 * ninguna). Las filas anteriores quedan a cero y con la ruta del personaje
 * intacta. Room valida el esquema tras migrar. La cadena completa queda
 * 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 9.
 */
val MIGRATION_8_9: Migration = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `settings` ADD COLUMN `lastUpdateCheckEpochMs` INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL(
            "ALTER TABLE `settings` ADD COLUMN `dismissedUpdateVersionCode` INTEGER NOT NULL DEFAULT 0",
        )
    }
}

/**
 * Migración explícita 9 → 10 (sin fallback destructivo: los datos previos se
 * conservan). Crea vacía `shop_item_defs` (objetos propios de tienda, con
 * soft delete) y añade al final de sus tablas (así quedan en las entidades):
 * `effect_state.coinsBoostUntilEpochMs`/`protectedEpochDay` (anulables, sin
 * defecto) y las columnas anulables de borrador del objeto propio en
 * `pending_config_changes` (los borradores antiguos quedan con null en lo
 * nuevo). El CREATE TABLE reproduce exactamente el esquema que Room espera
 * para la v10. La cadena completa queda 1 → 2 → … → 10.
 */
val MIGRATION_9_10: Migration = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `shop_item_defs` (`key` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, `description` TEXT NOT NULL, " +
                "`priceCoins` INTEGER NOT NULL, `limitType` TEXT NOT NULL, " +
                "`limitCount` INTEGER NOT NULL, `rarity` TEXT NOT NULL, " +
                "`iconKey` TEXT NOT NULL, `effectType` TEXT NOT NULL, " +
                "`deleted` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL, " +
                "PRIMARY KEY(`key`))",
        )
        db.execSQL("ALTER TABLE `effect_state` ADD COLUMN `coinsBoostUntilEpochMs` INTEGER")
        db.execSQL("ALTER TABLE `effect_state` ADD COLUMN `protectedEpochDay` INTEGER")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `shopItemKey` TEXT")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `description` TEXT")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `limitCount` INTEGER")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `rarity` TEXT")
        db.execSQL("ALTER TABLE `pending_config_changes` ADD COLUMN `effectType` TEXT")
    }
}

/**
 * Migración explícita 10 → 11 (sin fallback destructivo: los datos previos
 * se conservan). Añade al final de `settings` (así queda en la entidad) el
 * día de edición configurable `editWeekday`, INTEGER NOT NULL con defecto
 * `1` (lunes, ISO 1..7): las partidas anteriores quedan en lunes, como
 * hasta ahora, y con la ruta del personaje y el estado del chequeo de
 * actualización intactos. Room valida el esquema tras migrar. La cadena
 * completa queda 1 → 2 → … → 10 → 11.
 */
val MIGRATION_10_11: Migration = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `settings` ADD COLUMN `editWeekday` INTEGER NOT NULL DEFAULT 1",
        )
    }
}
