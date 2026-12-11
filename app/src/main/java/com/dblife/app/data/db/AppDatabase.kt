package com.dblife.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.dblife.app.data.dao.MissionCompletionDao
import com.dblife.app.data.dao.MissionDao
import com.dblife.app.data.dao.PlayerDao
import com.dblife.app.data.entity.MissionCompletionEntity
import com.dblife.app.data.entity.MissionEntity
import com.dblife.app.data.entity.PlayerStateEntity

/** Base de datos Room (Fase 1, versión 1). */
@Database(
    entities = [
        PlayerStateEntity::class,
        MissionEntity::class,
        MissionCompletionEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playerDao(): PlayerDao
    abstract fun missionDao(): MissionDao
    abstract fun missionCompletionDao(): MissionCompletionDao
}
