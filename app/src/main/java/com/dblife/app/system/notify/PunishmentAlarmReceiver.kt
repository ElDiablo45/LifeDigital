package com.dblife.app.system.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dblife.app.LifeDigitalApp
import com.dblife.app.domain.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Salto (futuro) del aviso «castigo a punto de vencer» (Fase 4).
 *
 * Llama a `consumePunishmentWarning(id)` y solo publica la notificación si
 * el dominio devuelve `true` (es la primera vez que se avisa de ese castigo
 * y sigue pendiente). Si devuelve `false` —ya avisado, cumplido, anulado o
 * expirado— no se muestra nada: nunca se duplica el aviso.
 *
 * Para el texto busca el reto en los castigos pendientes del repositorio
 * (sigue pendiente tras consumirse el aviso, solo cambia `warned`).
 *
 * El aviso inmediato NO pasa por aquí: lo publica directamente
 * [AndroidReminderScheduler.schedulePunishmentWarning] cuando el trigger ya
 * llegó (ver el KDoc de esa clase sobre la distinción F3).
 */
class PunishmentAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val punishmentId = intent?.getLongExtra(
            AndroidReminderScheduler.EXTRA_PUNISHMENT_ID,
            -1L,
        ) ?: -1L
        if (punishmentId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = repositoryOrNull(appContext) ?: return@launch
                val consumed = withTimeoutOrNull(QUERY_TIMEOUT_MS) {
                    repository.consumePunishmentWarning(punishmentId)
                } ?: false
                if (!consumed) return@launch
                val punishment = withTimeoutOrNull(QUERY_TIMEOUT_MS) {
                    repository.punishments.first()
                }?.firstOrNull { it.id == punishmentId }
                Notifications.publishPunishmentWarning(
                    context = appContext,
                    punishmentId = punishmentId,
                    punishmentName = punishment?.punishmentName,
                    missionName = punishment?.missionName,
                )
            } catch (e: Exception) {
                // Sin aviso esta vez: si el castigo sigue pendiente y sin
                // avisar, la liquidación del dominio lo intentará de nuevo.
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun repositoryOrNull(context: Context): GameRepository? = try {
        (context as LifeDigitalApp).container.repository
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val QUERY_TIMEOUT_MS: Long = 5_000L
    }
}
