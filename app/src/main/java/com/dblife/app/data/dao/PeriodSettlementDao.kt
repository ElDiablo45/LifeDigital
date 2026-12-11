package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.PeriodSettlementEntity

@Dao
interface PeriodSettlementDao {

    /**
     * Inserta la liquidación ignorando el conflicto con
     * UNIQUE(missionId, periodKey). Devuelve la fila insertada, o -1 si el
     * periodo ya estaba liquidado: el llamante solo genera castigo (y solo
     * resta la vida si ya venció) cuando la inserción es nueva.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSettlementIgnore(settlement: PeriodSettlementEntity): Long

    @Query("SELECT * FROM period_settlements WHERE missionId = :missionId AND periodKey = :periodKey")
    suspend fun getSettlement(missionId: Long, periodKey: String): PeriodSettlementEntity?
}
