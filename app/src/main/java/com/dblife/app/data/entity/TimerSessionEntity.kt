package com.dblife.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Sesión de temporizador persistida (Fase 4). [status] es el `name` del
 * enum de dominio (RUNNING/COMPLETED/CANCELLED). La transición desde
 * RUNNING es atómica en el DAO (`WHERE status = 'RUNNING'`): completar o
 * cancelar dos veces no aplica nada dos veces.
 */
@Entity(tableName = "timer_sessions")
data class TimerSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val missionId: Long,
    val startedAtEpochMs: Long,
    val endsAtEpochMs: Long,
    val status: String,
    /** Fin en reloj monótono al iniciar (0 en sesiones antiguas/sin dato). */
    val endsAtElapsedRealtimeMs: Long = 0,
    /** Contador de arranques del dispositivo al iniciar la sesión. */
    val bootCount: Int = 0,
)
