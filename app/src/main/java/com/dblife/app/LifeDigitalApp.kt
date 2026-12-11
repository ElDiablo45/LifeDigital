package com.dblife.app

import android.app.Application
import com.dblife.app.data.AppContainer

/**
 * Contenedor manual de dependencias (Fase 1: sin Hilt).
 * La UI obtiene el repositorio con `(applicationContext as LifeDigitalApp).container.repository`.
 */
class LifeDigitalApp : Application() {
    val container: AppContainer by lazy { AppContainer.create(this) }
}
