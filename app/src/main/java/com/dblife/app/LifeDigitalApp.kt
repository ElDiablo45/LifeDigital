package com.dblife.app

import android.app.Application
import com.dblife.app.data.AppContainer
import com.dblife.app.system.health.AndroidHealthDataSource
import com.dblife.app.system.notify.AndroidReminderScheduler

/**
 * Contenedor manual de dependencias (Fase 1: sin Hilt).
 * La UI obtiene el repositorio con `(applicationContext as LifeDigitalApp).container.repository`.
 *
 * Fase 4: pasa las implementaciones reales de sistema (Health Connect en
 * solo lectura y alarmas con AlarmManager). Ambas son perezosas/ligeras al
 * construir —sin crear el cliente de Health Connect ni tocar AlarmManager—,
 * para que los humos Robolectric puedan instanciar este contenedor sin
 * dispositivo ni servicios reales.
 */
class LifeDigitalApp : Application() {
    val container: AppContainer by lazy {
        AppContainer.create(
            context = this,
            healthDataSource = AndroidHealthDataSource(this),
            reminderScheduler = AndroidReminderScheduler(this),
        )
    }
}
