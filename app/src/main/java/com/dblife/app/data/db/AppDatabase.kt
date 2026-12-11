package com.dblife.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dblife.app.data.dao.InventoryDao
import com.dblife.app.data.dao.MissionCompletionDao
import com.dblife.app.data.dao.MissionDao
import com.dblife.app.data.dao.PendingConfigChangeDao
import com.dblife.app.data.dao.PeriodSettlementDao
import com.dblife.app.data.dao.PlayerDao
import com.dblife.app.data.dao.PunishmentDao
import com.dblife.app.data.dao.PurchaseLogDao
import com.dblife.app.data.dao.ResurrectionDao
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

/** Base de datos Room (Fase 2, versión 2). */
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
    ],
    version = 2,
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
