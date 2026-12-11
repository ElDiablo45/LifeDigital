package com.dblife.app.core

import android.content.Context
import android.os.SystemClock as AndroidSystemClock
import android.provider.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reloj inyectable de la app.
 *
 * Todo el dominio recibe un [Clock] y nunca lee la hora del sistema
 * directamente: así los tests pueden simular el cambio de día, semana
 * y mes con un reloj falso (ver FakeClock en los tests).
 *
 * Además del reloj de pared ([now]/[today]), expone el reloj monótono
 * ([elapsedRealtimeMs], milisegundos desde el arranque) y el contador de
 * arranques ([bootCount]): el temporizador los persiste al iniciar para que
 * adelantar la hora del sistema no pueda completar una sesión antes de tiempo
 * (si el dispositivo se reinicia, el bootCount cambia y se acepta la pared).
 */
interface Clock {
    fun today(): LocalDate
    fun now(): Instant

    /** Reloj monótono (no ajustable por la hora del sistema). */
    fun elapsedRealtimeMs(): Long = 0L

    /** Nº de arranques del dispositivo (Settings.Global.BOOT_COUNT); 0 si no aplica. */
    fun bootCount(): Int = 0
}

/** Reloj real del dispositivo. Es el ÚNICO sitio que lee la hora del sistema. */
class SystemClock(
    private val context: Context? = null,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : Clock {

    override fun today(): LocalDate = LocalDate.now(zone)

    override fun now(): Instant = Instant.now()

    override fun elapsedRealtimeMs(): Long = AndroidSystemClock.elapsedRealtime()

    override fun bootCount(): Int {
        val ctx = context ?: return 0
        return runCatching {
            Settings.Global.getInt(ctx.contentResolver, Settings.Global.BOOT_COUNT, 0)
        }.getOrDefault(0)
    }
}
