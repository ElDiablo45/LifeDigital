package com.dblife.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.dblife.app.data.entity.BlackOfferEntity
import kotlinx.coroutines.flow.Flow

/** DAO de la oferta diaria del mercado negro (Fase 3). */
@Dao
interface BlackOfferDao {

    /** Todas las ofertas (el repositorio filtra la de hoy según el reloj). */
    @Query("SELECT * FROM black_offers ORDER BY dateKey ASC")
    fun observeOffers(): Flow<List<BlackOfferEntity>>

    @Query("SELECT * FROM black_offers WHERE dateKey = :dateKey")
    suspend fun getOfferByDateKey(dateKey: String): BlackOfferEntity?

    @Query("SELECT * FROM black_offers WHERE id = :id")
    suspend fun getOffer(id: Long): BlackOfferEntity?

    /**
     * Inserta la oferta del día ignorando el conflicto con UNIQUE(dateKey):
     * devuelve la fila insertada, o -1 si ese día ya tenía oferta (gana la
     * primera: el resto del día la oferta no cambia).
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOfferIgnore(offer: BlackOfferEntity): Long
}
